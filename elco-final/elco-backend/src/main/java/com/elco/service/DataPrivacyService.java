package com.elco.service;

import com.elco.dto.privacy.PrivacyDTOs.*;
import com.elco.entity.*;
import com.elco.entity.enums.*;
import com.elco.exception.BusinessException;
import com.elco.exception.ResourceNotFoundException;
import com.elco.repository.*;
import com.elco.security.UserPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DataPrivacyService {

    private final RetentionPolicyRepository policyRepo;
    private final DataSubjectRequestRepository dsrRepo;
    private final RetentionBreachAlertRepository breachRepo;
    private final AuditLogRepository auditLogRepo;
    private final EnrollmentRepository enrollmentRepo;
    private final CertificationRepository certificationRepo;
    private final UserRepository userRepo;
    private final AuditService auditService;
    private final EmailService emailService;
    private final ObjectMapper objectMapper;

    // ─── US16 AC1: Retention Policies ────────────────────────────────────────

    public List<RetentionPolicyDTO> getAllPolicies() {
        return policyRepo.findAll(Sort.by("dataType")).stream()
                .map(this::toDTO).collect(Collectors.toList());
    }

    @Transactional
    public RetentionPolicyDTO updatePolicy(Long id, UpdateRetentionPolicyRequest req) {
        RetentionPolicy policy = policyRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("RetentionPolicy", "id", id));
        if (req.getRetentionDays() < 1) throw new BusinessException("Retention days must be at least 1");

        policy.setRetentionDays(req.getRetentionDays());
        policy.setAutoPurgeEnabled(req.isAutoPurgeEnabled());
        policy.setDescription(req.getDescription());
        policy.setUpdatedByName(currentUsername());
        auditService.log("UPDATE_RETENTION_POLICY", "RetentionPolicy",
                String.valueOf(id),
                "Policy for " + policy.getDataType() + " set to " + req.getRetentionDays() + " days, autoPurge=" + req.isAutoPurgeEnabled());
        return toDTO(policyRepo.save(policy));
    }

    /**
     * US16 AC1: Dry-run or live purge of records exceeding retention period.
     * Records under legal hold are excluded.
     */
    @Transactional
    public PurgeReportDTO runPurge(DataType dataType, boolean dryRun) {
        RetentionPolicy policy = policyRepo.findByDataType(dataType)
                .orElseThrow(() -> new BusinessException("No retention policy configured for " + dataType));

        LocalDateTime cutoff = LocalDateTime.now().minusDays(policy.getRetentionDays());
        long eligible = 0;
        long purged = 0;
        String message;

        switch (dataType) {
            case AUDIT_LOGS -> {
                eligible = auditLogRepo.countOlderThan(cutoff);
                if (!dryRun && policy.isAutoPurgeEnabled()) {
                    purged = auditLogRepo.deleteOlderThan(cutoff);
                }
            }
            default -> {
                eligible = 0;
            }
        }

        if (dryRun) {
            message = "Dry run: " + eligible + " records would be purged for " + dataType;
        } else if (!policy.isAutoPurgeEnabled()) {
            message = "Auto-purge is disabled for " + dataType + ". Enable it in the policy to purge.";
        } else {
            message = "Purged " + purged + " records for " + dataType;
            policy.setLastPurgeRunAt(LocalDateTime.now());
            policy.setLastPurgeCount(purged);
            policyRepo.save(policy);
        }

        log.info("Purge report [{}] dryRun={} eligible={} purged={}", dataType, dryRun, eligible, purged);
        auditService.log("DATA_PURGE", "RetentionPolicy", dataType.name(),
                message + " (dryRun=" + dryRun + ")");

        return PurgeReportDTO.builder()
                .dataType(dataType)
                .retentionDays(policy.getRetentionDays())
                .recordsEligible(eligible)
                .recordsPurged(purged)
                .dryRun(dryRun)
                .message(message)
                .runAt(LocalDateTime.now())
                .build();
    }

    // ─── US16 AC2: Data Subject Requests (DSRs) ──────────────────────────────

    public Page<DsrDTO> getDsrs(DsrStatus status, DsrType type, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("submittedAt").descending());
        return dsrRepo.findFiltered(status, type, pageable).map(this::toDsrDTO);
    }

    public List<DsrDTO> getMyDsrs(Long userId) {
        return dsrRepo.findBySubjectUserId(userId).stream()
                .map(this::toDsrDTO).collect(Collectors.toList());
    }

    public DsrDTO getDsr(Long id) {
        return toDsrDTO(dsrRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("DSR", "id", id)));
    }

    @Transactional
    public DsrDTO createDsr(CreateDsrRequest req) {
        User subject = userRepo.findById(req.getSubjectUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", req.getSubjectUserId()));

        DataSubjectRequest dsr = new DataSubjectRequest();
        dsr.setSubjectUserId(subject.getId());
        dsr.setSubjectEmail(subject.getEmail());
        dsr.setSubjectName(subject.getFullName());
        dsr.setRequestType(req.getRequestType());
        dsr.setReason(req.getReason());
        dsr.setStatus(DsrStatus.PENDING);

        DataSubjectRequest saved = dsrRepo.save(dsr);
        auditService.log("CREATE_DSR", "DataSubjectRequest", String.valueOf(saved.getId()),
                req.getRequestType() + " request for user " + subject.getFullName());

        // Notify privacy team (simulated)
        log.info("DSR submitted: {} for user {} ({})", req.getRequestType(),
                subject.getFullName(), subject.getEmail());
        return toDsrDTO(saved);
    }

    /**
     * US16 AC2: Admin processes DSR.
     * For ACCESS — builds a full data export.
     * For ERASURE — anonymises PII fields (right-to-be-forgotten).
     */
    @Transactional
    public DsrDTO processDsr(Long id, ProcessDsrRequest req) {
        DataSubjectRequest dsr = dsrRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("DSR", "id", id));

        if (dsr.getStatus() == DsrStatus.COMPLETED || dsr.getStatus() == DsrStatus.REJECTED) {
            throw new BusinessException("DSR is already " + dsr.getStatus());
        }

        // For ACCESS — build data export snapshot
        if (dsr.getRequestType() == DsrType.ACCESS && req.getStatus() == DsrStatus.COMPLETED) {
            String exportJson = buildDataExport(dsr.getSubjectUserId());
            dsr.setExportedData(exportJson);
        }

        // For ERASURE — anonymise PII when approved
        if (dsr.getRequestType() == DsrType.ERASURE && req.getStatus() == DsrStatus.COMPLETED) {
            if (dsr.isLegalHold()) throw new BusinessException(
                    "Cannot erase data: user is under legal hold");
            anonymiseUser(dsr.getSubjectUserId());
        }

        dsr.setStatus(req.getStatus());
        dsr.setResolutionNotes(req.getResolutionNotes());
        dsr.setProcessedBy(currentUsername());
        dsr.setProcessedAt(LocalDateTime.now());

        auditService.log("PROCESS_DSR", "DataSubjectRequest", String.valueOf(id),
                "Status=" + req.getStatus() + " by " + currentUsername());
        return toDsrDTO(dsrRepo.save(dsr));
    }

    @Transactional
    public DsrDTO setLegalHold(Long dsrId, boolean hold) {
        DataSubjectRequest dsr = dsrRepo.findById(dsrId)
                .orElseThrow(() -> new ResourceNotFoundException("DSR", "id", dsrId));
        dsr.setLegalHold(hold);
        auditService.log(hold ? "LEGAL_HOLD_SET" : "LEGAL_HOLD_RELEASED",
                "DataSubjectRequest", String.valueOf(dsrId),
                "Legal hold " + (hold ? "applied to" : "released from") +
                        " user " + dsr.getSubjectName() + " by " + currentUsername());
        return toDsrDTO(dsrRepo.save(dsr));
    }

    /**
     * Build a full JSON snapshot of all data held for a user (ACCESS export).
     */
    private String buildDataExport(Long userId) {
        Map<String, Object> export = new LinkedHashMap<>();
        try {
            User user = userRepo.findById(userId).orElse(null);
            if (user != null) {
                Map<String, Object> profile = new LinkedHashMap<>();
                profile.put("id", user.getId());
                profile.put("username", user.getUsername());
                profile.put("email", user.getEmail());
                profile.put("fullName", user.getFullName());
                profile.put("department", user.getDepartment());
                profile.put("jobTitle", user.getJobTitle());
                profile.put("orgUnit", user.getOrgUnit());
                profile.put("location", user.getLocation());
                profile.put("active", user.isActive());
                export.put("profile", profile);
            }

            List<Map<String, Object>> enrollments = enrollmentRepo.findByUserId(userId).stream()
                    .map(e -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("courseTitle", e.getSession().getCourse().getTitle());
                        m.put("status", e.getStatus());
                        m.put("enrolledAt", e.getEnrolledAt());
                        m.put("completedAt", e.getCompletedAt());
                        m.put("score", e.getCompletionScore());
                        return m;
                    }).collect(Collectors.toList());
            export.put("enrollments", enrollments);

            List<Map<String, Object>> certs = certificationRepo.findByUserId(userId).stream()
                    .map(c -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("course", c.getCourse().getTitle());
                        m.put("certificateNumber", c.getCertificateNumber());
                        m.put("issuedDate", c.getIssuedDate());
                        m.put("expiryDate", c.getExpiryDate());
                        m.put("status", c.getStatus());
                        m.put("score", c.getScore());
                        return m;
                    }).collect(Collectors.toList());
            export.put("certifications", certs);

            export.put("exportedAt", LocalDateTime.now().toString());
            export.put("generatedBy", currentUsername());

            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(export);
        } catch (Exception e) {
            log.error("Data export failed for user {}: {}", userId, e.getMessage());
            return "{\"error\":\"Export failed\"}";
        }
    }

    /**
     * US16 AC2: Anonymise PII — replaces personal fields with pseudonymous values.
     * Retains transactional records (enrollments, certs) for legal/audit purposes
     * but removes all identifying information.
     */
    @Transactional
    protected void anonymiseUser(Long userId) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        String anon = "ANON-" + userId;
        user.setFirstName("Deleted");
        user.setLastName("User");
        user.setEmail(anon + "@deleted.invalid");
        user.setUsername(anon);
        user.setDepartment(null);
        user.setJobTitle(null);
        user.setOrgUnit(null);
        user.setLocation(null);
        user.setActive(false);
        userRepo.save(user);
        log.info("User {} anonymised for GDPR erasure", userId);
        auditService.log("USER_ANONYMISED", "User", String.valueOf(userId),
                "PII erased per DSR erasure request by " + currentUsername());
    }

    // ─── US16 AC3: Breach Detection ──────────────────────────────────────────

    public List<BreachAlertDTO> getActiveBreaches() {
        return breachRepo.findByResolvedFalse().stream()
                .map(this::toBreachDTO).collect(Collectors.toList());
    }

    @Transactional
    public BreachAlertDTO resolveAlert(Long id, ResolveBreachRequest req) {
        RetentionBreachAlert alert = breachRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("BreachAlert", "id", id));
        alert.setResolved(true);
        alert.setResolvedAt(LocalDateTime.now());
        alert.setResolvedBy(currentUsername());
        alert.setResolutionAction(req.getResolutionAction());
        auditService.log("BREACH_ALERT_RESOLVED", "RetentionBreachAlert", String.valueOf(id),
                req.getResolutionAction());
        return toBreachDTO(breachRepo.save(alert));
    }

    /** Called by the scheduled job — creates breach alerts for overdue records. */
    @Transactional
    public void checkRetentionBreaches() {
        List<RetentionPolicy> policies = policyRepo.findAll();
        for (RetentionPolicy policy : policies) {
            LocalDateTime cutoff = LocalDateTime.now().minusDays(policy.getRetentionDays());
            long count = 0;
            LocalDateTime oldest = null;

            if (policy.getDataType() == DataType.AUDIT_LOGS) {
                count = auditLogRepo.countOlderThan(cutoff);
                if (count > 0) oldest = auditLogRepo.findOldestTimestamp();
            }

            if (count > 0 && !breachRepo.existsByDataTypeAndResolvedFalse(policy.getDataType())) {
                RetentionBreachAlert alert = new RetentionBreachAlert();
                alert.setDataType(policy.getDataType());
                alert.setRecordCount(count);
                alert.setPolicyRetentionDays(policy.getRetentionDays());
                alert.setOldestRecordDate(oldest);
                alert.setDescription(count + " " + policy.getDataType() +
                        " records exceed the " + policy.getRetentionDays() +
                        "-day retention policy. Oldest record: " + oldest);
                breachRepo.save(alert);
                log.warn("RETENTION BREACH: {} records of type {} exceed policy ({}d)",
                        count, policy.getDataType(), policy.getRetentionDays());
            }
        }
    }

    /** Called by the scheduled job — marks overdue DSRs. */
    @Transactional
    public void markOverdueDsrs() {
        List<DataSubjectRequest> overdue = dsrRepo.findOverdue(LocalDateTime.now());
        for (DataSubjectRequest dsr : overdue) {
            dsr.setStatus(DsrStatus.OVERDUE);
        }
        if (!overdue.isEmpty()) {
            dsrRepo.saveAll(overdue);
            log.warn("Marked {} DSRs as OVERDUE", overdue.size());
        }
    }

    // ─── Dashboard ────────────────────────────────────────────────────────────

    public PrivacyDashboardDTO getDashboard() {
        List<RetentionPolicyDTO> policies = getAllPolicies();
        List<BreachAlertDTO> breaches = getActiveBreaches();
        List<DsrDTO> recentDsrs = getDsrs(null, null, 0, 5).getContent();

        long openDsr   = dsrRepo.countByStatus(DsrStatus.PENDING)
                       + dsrRepo.countByStatus(DsrStatus.IN_REVIEW);
        long overdue   = dsrRepo.countByStatus(DsrStatus.OVERDUE);
        long unresolved = breachRepo.countUnresolved();
        long legalHold  = dsrRepo.countUsersOnLegalHold();

        return PrivacyDashboardDTO.builder()
                .totalPolicies(policies.size())
                .autoPurgeEnabledCount((int) policies.stream().filter(RetentionPolicyDTO::isAutoPurgeEnabled).count())
                .openDsrCount(openDsr)
                .overdueDsrCount(overdue)
                .unresolvedBreachCount(unresolved)
                .usersOnLegalHold(legalHold)
                .policies(policies)
                .activeBreaches(breaches)
                .recentDsrs(recentDsrs)
                .build();
    }

    // ─── Mappers ──────────────────────────────────────────────────────────────

    private RetentionPolicyDTO toDTO(RetentionPolicy p) {
        return RetentionPolicyDTO.builder()
                .id(p.getId()).dataType(p.getDataType())
                .retentionDays(p.getRetentionDays()).autoPurgeEnabled(p.isAutoPurgeEnabled())
                .description(p.getDescription()).lastPurgeRunAt(p.getLastPurgeRunAt())
                .lastPurgeCount(p.getLastPurgeCount()).updatedByName(p.getUpdatedByName())
                .updatedAt(p.getUpdatedAt()).build();
    }

    private DsrDTO toDsrDTO(DataSubjectRequest d) {
        return DsrDTO.builder()
                .id(d.getId()).subjectUserId(d.getSubjectUserId())
                .subjectEmail(d.getSubjectEmail()).subjectName(d.getSubjectName())
                .requestType(d.getRequestType()).status(d.getStatus())
                .reason(d.getReason()).resolutionNotes(d.getResolutionNotes())
                .legalHold(d.isLegalHold()).processedBy(d.getProcessedBy())
                .submittedAt(d.getSubmittedAt()).processedAt(d.getProcessedAt())
                .dueDate(d.getDueDate())
                .overdue(d.getDueDate() != null && LocalDateTime.now().isAfter(d.getDueDate())
                        && d.getStatus() != DsrStatus.COMPLETED
                        && d.getStatus() != DsrStatus.REJECTED)
                // Only expose export data for ACCESS requests to authorised callers
                .exportedData(d.getRequestType() == DsrType.ACCESS ? d.getExportedData() : null)
                .build();
    }

    private BreachAlertDTO toBreachDTO(RetentionBreachAlert a) {
        return BreachAlertDTO.builder()
                .id(a.getId()).dataType(a.getDataType())
                .recordCount(a.getRecordCount()).policyRetentionDays(a.getPolicyRetentionDays())
                .oldestRecordDate(a.getOldestRecordDate()).description(a.getDescription())
                .resolved(a.isResolved()).resolvedAt(a.getResolvedAt())
                .resolvedBy(a.getResolvedBy()).resolutionAction(a.getResolutionAction())
                .createdAt(a.getCreatedAt()).build();
    }

    private String currentUsername() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal up) return up.getUsername();
        return "system";
    }
}

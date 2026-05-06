package com.elco.service;

import com.elco.common.PagedResponse;
import com.elco.dto.compliance.*;
import com.elco.entity.*;
import com.elco.entity.enums.EnrollmentStatus;
import com.elco.exception.BusinessException;
import com.elco.exception.ResourceNotFoundException;
import com.elco.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * US05 – Core service for mandatory training assignments, recurrence,
 * grace periods, non-compliance dashboards, and audit-ready export.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ComplianceService {

    private final MandatoryAssignmentRepository assignmentRepo;
    private final ComplianceStatusRepository statusRepo;
    private final CourseRepository courseRepo;
    private final UserRepository userRepo;
    private final EnrollmentRepository enrollmentRepo;

    // ─────────────────────────────────────────────────────────────────────
    // Assignment CRUD
    // ─────────────────────────────────────────────────────────────────────

    /** US05: Create a mandatory assignment with recurrence + grace period */
    @Transactional
    public MandatoryAssignmentDTO createAssignment(CreateAssignmentRequest req) {
        Course course = courseRepo.findById(req.getCourseId())
            .orElseThrow(() -> new ResourceNotFoundException("Course", "id", req.getCourseId()));

        String recurrence = req.getRecurrence() != null ? req.getRecurrence().toUpperCase() : "ANNUAL";
        if (!Set.of("NONE", "ANNUAL", "QUARTERLY").contains(recurrence)) {
            throw new BusinessException("recurrence must be NONE, ANNUAL, or QUARTERLY");
        }

        MandatoryAssignment assignment = new MandatoryAssignment();
        assignment.setCourse(course);
        assignment.setTargetOrgUnit(req.getTargetOrgUnit());
        assignment.setTargetRole(req.getTargetRole());
        assignment.setTargetLocation(req.getTargetLocation());
        assignment.setRecurrence(recurrence);
        assignment.setGracePeriodDays(req.getGracePeriodDays());
        assignment.setNotes(req.getNotes());
        assignment.setActive(true);

        LocalDate anchor = req.getRecurrenceAnchor() != null ? req.getRecurrenceAnchor() : LocalDate.now();
        assignment.setRecurrenceAnchor(anchor);
        computeAndSetCycleWindow(assignment, anchor);

        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null) assignment.setCreatedByUsername(auth.getName());

        MandatoryAssignment saved = assignmentRepo.save(assignment);

        // Immediately create ComplianceStatus rows for all matching users
        provisionStatusRows(saved);

        log.info("Created mandatory assignment {} for course '{}' recurrence={}",
            saved.getId(), course.getTitle(), recurrence);
        return toAssignmentDTO(saved);
    }

    @Transactional(readOnly = true)
    public List<MandatoryAssignmentDTO> getAllAssignments() {
        return assignmentRepo.findByActiveTrue().stream()
            .map(this::toAssignmentDTOWithCounts)
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public MandatoryAssignmentDTO getAssignment(Long id) {
        return toAssignmentDTOWithCounts(assignmentRepo.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("MandatoryAssignment", "id", id)));
    }

    @Transactional
    public MandatoryAssignmentDTO deactivate(Long id) {
        MandatoryAssignment a = assignmentRepo.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("MandatoryAssignment", "id", id));
        a.setActive(false);
        return toAssignmentDTO(assignmentRepo.save(a));
    }

    // ─────────────────────────────────────────────────────────────────────
    // Non-compliance dashboard
    // ─────────────────────────────────────────────────────────────────────

    /**
     * US05: Non-compliance dashboard — aggregated view by org unit and manager.
     * Acceptance criterion: "Non-compliance dashboards by org/manager"
     */
    @Transactional(readOnly = true)
    public NonComplianceSummaryDTO getNonComplianceSummary() {
        List<ComplianceStatus> allStatuses = statusRepo.findAll();

        long total         = allStatuses.size();
        long compliant     = allStatuses.stream().filter(s -> "COMPLIANT".equals(s.getStatus())).count();
        long nonCompliant  = allStatuses.stream().filter(s -> "NON_COMPLIANT".equals(s.getStatus())).count();
        long pending       = allStatuses.stream().filter(s -> "PENDING".equals(s.getStatus())).count();
        double rate        = total > 0 ? (compliant * 100.0 / total) : 0;

        // ── Group by org unit ─────────────────────────────────────────────
        Map<String, Map<String, Long>> byOrg = new LinkedHashMap<>();
        for (ComplianceStatus cs : allStatuses) {
            String org = cs.getUser().getOrgUnit() != null ? cs.getUser().getOrgUnit() : "Unknown";
            byOrg.computeIfAbsent(org, k -> new HashMap<>())
                 .merge(cs.getStatus(), 1L, Long::sum);
        }
        List<NonComplianceSummaryDTO.OrgGroupDTO> byOrgList = byOrg.entrySet().stream()
            .map(e -> {
                Map<String, Long> counts = e.getValue();
                long c  = counts.getOrDefault("COMPLIANT", 0L);
                long nc = counts.getOrDefault("NON_COMPLIANT", 0L);
                long p  = counts.getOrDefault("PENDING", 0L);
                long t  = c + nc + p + counts.getOrDefault("WAIVED", 0L);
                return NonComplianceSummaryDTO.OrgGroupDTO.builder()
                    .orgUnit(e.getKey()).total(t).compliant(c)
                    .nonCompliant(nc).pending(p)
                    .complianceRate(t > 0 ? (c * 100.0 / t) : 0)
                    .build();
            })
            .sorted(Comparator.comparingDouble(NonComplianceSummaryDTO.OrgGroupDTO::getComplianceRate))
            .collect(Collectors.toList());

        // ── Group by manager ──────────────────────────────────────────────
        Map<Long, Map<String, Long>> byMgr = new LinkedHashMap<>();
        Map<Long, String> mgrNames = new HashMap<>();
        for (ComplianceStatus cs : allStatuses) {
            Long mid = cs.getUser().getManagerId();
            if (mid == null) continue;
            byMgr.computeIfAbsent(mid, k -> new HashMap<>())
                 .merge(cs.getStatus(), 1L, Long::sum);
        }
        // Resolve manager names
        Set<Long> mgrIds = byMgr.keySet();
        if (!mgrIds.isEmpty()) {
            userRepo.findAllById(mgrIds).forEach(u -> mgrNames.put(u.getId(), u.getFullName()));
        }
        List<NonComplianceSummaryDTO.ManagerGroupDTO> byMgrList = byMgr.entrySet().stream()
            .map(e -> {
                Map<String, Long> counts = e.getValue();
                long c  = counts.getOrDefault("COMPLIANT", 0L);
                long nc = counts.getOrDefault("NON_COMPLIANT", 0L);
                long p  = counts.getOrDefault("PENDING", 0L);
                long t  = c + nc + p + counts.getOrDefault("WAIVED", 0L);
                return NonComplianceSummaryDTO.ManagerGroupDTO.builder()
                    .managerId(e.getKey())
                    .managerName(mgrNames.getOrDefault(e.getKey(), "Unknown"))
                    .total(t).compliant(c).nonCompliant(nc).pending(p)
                    .complianceRate(t > 0 ? (c * 100.0 / t) : 0)
                    .build();
            })
            .sorted(Comparator.comparingDouble(NonComplianceSummaryDTO.ManagerGroupDTO::getComplianceRate))
            .collect(Collectors.toList());

        // ── Individual non-compliant rows ─────────────────────────────────
        List<ComplianceStatusDTO> nonCompliantRecords = allStatuses.stream()
            .filter(s -> "NON_COMPLIANT".equals(s.getStatus()))
            .map(this::toStatusDTO)
            .collect(Collectors.toList());

        return NonComplianceSummaryDTO.builder()
            .totalAssignments(assignmentRepo.count())
            .totalUsersInScope(total)
            .compliantCount(compliant)
            .nonCompliantCount(nonCompliant)
            .pendingCount(pending)
            .overallComplianceRate(Math.round(rate * 10.0) / 10.0)
            .byOrgUnit(byOrgList)
            .byManager(byMgrList)
            .nonCompliantRecords(nonCompliantRecords)
            .build();
    }

    /** US05: Filtered paginated compliance records — used by admin grid */
    @Transactional(readOnly = true)
    public PagedResponse<ComplianceStatusDTO> getComplianceRecords(
            String status, String orgUnit, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("cycleDeadline").ascending());
        Page<ComplianceStatus> records = statusRepo.findFiltered(
            isBlank(status) ? null : status,
            isBlank(orgUnit) ? null : orgUnit,
            pageable
        );
        return PagedResponse.from(records.map(this::toStatusDTO));
    }

    /** US05: Manager's own team compliance view */
    @Transactional(readOnly = true)
    public List<ComplianceStatusDTO> getMyTeamCompliance(Long managerId, String status) {
        return statusRepo.findByManagerId(managerId, isBlank(status) ? null : status)
            .stream().map(this::toStatusDTO).collect(Collectors.toList());
    }

    /** US05: A single learner's compliance overview */
    @Transactional(readOnly = true)
    public List<ComplianceStatusDTO> getUserCompliance(Long userId) {
        return statusRepo.findByUserId(userId)
            .stream().map(this::toStatusDTO).collect(Collectors.toList());
    }

    /** US05: Admin waives a specific non-compliance record */
    @Transactional
    public ComplianceStatusDTO waive(Long statusId, String note) {
        ComplianceStatus cs = statusRepo.findById(statusId)
            .orElseThrow(() -> new ResourceNotFoundException("ComplianceStatus", "id", statusId));
        cs.setStatus("WAIVED");
        cs.setWaiverNote(note);
        return toStatusDTO(statusRepo.save(cs));
    }

    // ─────────────────────────────────────────────────────────────────────
    // Export — digital-signature audit log
    // ─────────────────────────────────────────────────────────────────────

    /**
     * US05: Generate an exportable CSV of signed completion records.
     * Acceptance criterion: "Exportable completion logs with digital signatures for audits"
     *
     * Each row contains a SHA-256 signature token so auditors can verify
     * the record has not been modified after completion.
     */
    @Transactional(readOnly = true)
    public byte[] exportCompletionLogCsv(String orgUnit) {
        List<ComplianceStatus> records = statusRepo.findSignedCompletions(
            isBlank(orgUnit) ? null : orgUnit);

        StringBuilder sb = new StringBuilder();
        sb.append("userId,userName,userEmail,department,orgUnit,courseId,courseTitle,")
          .append("recurrence,cycleStart,cycleDue,completedAt,score,status,signatureToken\n");

        DateTimeFormatter dt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        DateTimeFormatter dts = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        for (ComplianceStatus cs : records) {
            User u   = cs.getUser();
            Course c = cs.getAssignment().getCourse();
            sb.append(csv(String.valueOf(u.getId())))
              .append(",").append(csv(u.getFullName()))
              .append(",").append(csv(u.getEmail()))
              .append(",").append(csv(u.getDepartment()))
              .append(",").append(csv(u.getOrgUnit()))
              .append(",").append(csv(String.valueOf(c.getId())))
              .append(",").append(csv(c.getTitle()))
              .append(",").append(csv(cs.getAssignment().getRecurrence()))
              .append(",").append(csv(cs.getCycleStart() != null ? cs.getCycleStart().format(dt) : ""))
              .append(",").append(csv(cs.getCycleDue() != null ? cs.getCycleDue().format(dt) : ""))
              .append(",").append(csv(cs.getCompletedAt() != null ? cs.getCompletedAt().format(dts) : ""))
              .append(",").append(csv(cs.getCompletionScore() != null ? String.valueOf(cs.getCompletionScore()) : ""))
              .append(",").append(csv(cs.getStatus()))
              .append(",").append(csv(cs.getSignatureToken()))
              .append("\n");
        }
        return sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    // ─────────────────────────────────────────────────────────────────────
    // Called by EnrollmentService after a course is completed
    // ─────────────────────────────────────────────────────────────────────

    /**
     * US05: Mark compliance COMPLIANT when a user completes a mandatory course.
     * Called from EnrollmentService.completeEnrollment().
     * Generates and stores the digital signature token.
     */
    @Transactional
    public void markCompliant(Long userId, Long courseId, LocalDateTime completedAt, Integer score) {
        User user = userRepo.findById(userId).orElse(null);
        if (user == null) return;

        List<MandatoryAssignment> relevant = assignmentRepo.findMatchingForUser(
            user.getOrgUnit(), user.getLocation());

        for (MandatoryAssignment a : relevant) {
            if (!a.getCourse().getId().equals(courseId)) continue;
            if (!matchesScope(user, a)) continue;
            statusRepo.findByUserIdAndAssignmentIdAndCycleStart(
                userId, a.getId(), a.getCurrentCycleStart()).ifPresent(cs -> {
                if (!"COMPLIANT".equals(cs.getStatus())) {
                    cs.setStatus("COMPLIANT");
                    cs.setCompletedAt(completedAt);
                    cs.setCompletionScore(score);
                    cs.setSignatureToken(generateSignature(userId, courseId, completedAt, score));
                    statusRepo.save(cs);
                    log.info("User {} marked COMPLIANT for assignment {} (course {})",
                        userId, a.getId(), courseId);
                }
            });
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    // Recurrence job support (called by RecurrenceJob scheduler)
    // ─────────────────────────────────────────────────────────────────────

    /**
     * US05: Called nightly by RecurrenceJob.
     * For each recurring assignment, checks if the current cycle has ended.
     * If so, starts a new cycle and marks non-compliant users from the old cycle.
     */
    @Transactional
    public void processRecurrenceCycles() {
        List<MandatoryAssignment> recurring = assignmentRepo.findActiveRecurring();
        LocalDate today = LocalDate.now();

        for (MandatoryAssignment a : recurring) {
            if (a.getCurrentCycleDeadline() == null) continue;

            // Cycle has ended (deadline passed) → start new cycle
            if (!today.isBefore(a.getCurrentCycleDeadline())) {
                // Mark all still-PENDING as NON_COMPLIANT
                List<ComplianceStatus> pending = statusRepo.findByAssignmentId(a.getId())
                    .stream()
                    .filter(cs -> "PENDING".equals(cs.getStatus()))
                    .collect(Collectors.toList());
                pending.forEach(cs -> cs.setStatus("NON_COMPLIANT"));
                if (!pending.isEmpty()) {
                    statusRepo.saveAll(pending);
                    log.info("Marked {} users NON_COMPLIANT for assignment {} cycle end",
                        pending.size(), a.getId());
                }

                // Advance to next cycle
                LocalDate newAnchor = nextCycleAnchor(a);
                computeAndSetCycleWindow(a, newAnchor);
                assignmentRepo.save(a);

                // Create fresh PENDING rows for the new cycle
                provisionStatusRows(a);
                log.info("Advanced assignment {} to new {} cycle starting {}",
                    a.getId(), a.getRecurrence(), newAnchor);
            } else {
                // Still in current cycle — mark PENDING-past-due as NON_COMPLIANT
                statusRepo.findByAssignmentId(a.getId()).stream()
                    .filter(cs -> "PENDING".equals(cs.getStatus())
                        && cs.getCycleDeadline() != null
                        && !today.isBefore(cs.getCycleDeadline()))
                    .forEach(cs -> {
                        cs.setStatus("NON_COMPLIANT");
                        statusRepo.save(cs);
                    });
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    // Private helpers
    // ─────────────────────────────────────────────────────────────────────

    /** Compute currentCycleStart, currentCycleDue, currentCycleDeadline from anchor */
    private void computeAndSetCycleWindow(MandatoryAssignment a, LocalDate anchor) {
        a.setRecurrenceAnchor(anchor);
        a.setCurrentCycleStart(anchor);
        LocalDate due = switch (a.getRecurrence()) {
            case "ANNUAL"    -> anchor.plusYears(1);
            case "QUARTERLY" -> anchor.plusMonths(3);
            default          -> anchor.plusYears(100); // NONE = far future
        };
        a.setCurrentCycleDue(due);
        a.setCurrentCycleDeadline(due.plusDays(a.getGracePeriodDays()));
    }

    /** Compute the anchor for the next recurrence cycle */
    private LocalDate nextCycleAnchor(MandatoryAssignment a) {
        return switch (a.getRecurrence()) {
            case "ANNUAL"    -> a.getCurrentCycleStart().plusYears(1);
            case "QUARTERLY" -> a.getCurrentCycleStart().plusMonths(3);
            default          -> a.getCurrentCycleStart().plusYears(100);
        };
    }

    /**
     * Create ComplianceStatus rows for every active user who matches
     * this assignment's targeting scope.
     * Skips users who already have a COMPLIANT or WAIVED row for this assignment.
     */
    private void provisionStatusRows(MandatoryAssignment a) {
        List<User> allUsers = userRepo.findAll().stream()
            .filter(User::isActive)
            .filter(u -> matchesScope(u, a))
            .collect(Collectors.toList());

        for (User u : allUsers) {
            if (statusRepo.existsByUserIdAndAssignmentIdAndCycleStart(
                    u.getId(), a.getId(), a.getCurrentCycleStart())) {
                // Existing current-cycle rows keep completed/waived state.
                statusRepo.findByUserIdAndAssignmentIdAndCycleStart(
                        u.getId(), a.getId(), a.getCurrentCycleStart()).ifPresent(cs -> {
                    if (!Set.of("COMPLIANT", "WAIVED").contains(cs.getStatus())) {
                        cs.setStatus("PENDING");
                        cs.setCompletedAt(null);
                        cs.setCompletionScore(null);
                        cs.setSignatureToken(null);
                        cs.setCycleStart(a.getCurrentCycleStart());
                        cs.setCycleDue(a.getCurrentCycleDue());
                        cs.setCycleDeadline(a.getCurrentCycleDeadline());
                        statusRepo.save(cs);
                    }
                });
            } else {
                // Check if they already completed the course in this cycle
                boolean alreadyDone = enrollmentRepo
                    .findByUserIdAndCourseId(u.getId(), a.getCourse().getId())
                    .stream()
                    .anyMatch(e -> e.getStatus() == EnrollmentStatus.COMPLETED
                        && e.getCompletedAt() != null
                        && !e.getCompletedAt().toLocalDate().isBefore(a.getCurrentCycleStart()));

                ComplianceStatus cs = new ComplianceStatus();
                cs.setUser(u);
                cs.setAssignment(a);
                cs.setCycleStart(a.getCurrentCycleStart());
                cs.setCycleDue(a.getCurrentCycleDue());
                cs.setCycleDeadline(a.getCurrentCycleDeadline());

                if (alreadyDone) {
                    cs.setStatus("COMPLIANT");
                    cs.setCompletedAt(
                        enrollmentRepo.findByUserIdAndCourseId(u.getId(), a.getCourse().getId())
                            .stream()
                            .filter(e -> e.getStatus() == EnrollmentStatus.COMPLETED)
                            .map(e -> e.getCompletedAt())
                            .filter(Objects::nonNull)
                            .findFirst().orElse(null));
                    cs.setSignatureToken(generateSignature(
                        u.getId(), a.getCourse().getId(), cs.getCompletedAt(), null));
                } else {
                    cs.setStatus("PENDING");
                }
                statusRepo.save(cs);
            }
        }
        log.info("Provisioned compliance rows for {} users on assignment {}",
            allUsers.size(), a.getId());
    }

    /** Check if a user falls within the assignment's targeting scope */
    private boolean matchesScope(User u, MandatoryAssignment a) {
        if (a.getTargetOrgUnit() != null && !a.getTargetOrgUnit().equals(u.getOrgUnit())) return false;
        if (a.getTargetLocation() != null && !a.getTargetLocation().equals(u.getLocation())) return false;
        if (a.getTargetRole() != null) {
            boolean hasRole = u.getRoles().stream()
                .anyMatch(r -> r.getName().name().equals(a.getTargetRole()));
            if (!hasRole) return false;
        }
        return true;
    }

    /**
     * US05: Generate a SHA-256 signature for a completion record.
     * Token = hex(SHA-256("userId|courseId|completedAt|score"))
     * Tamper-evident: any change to these fields invalidates the token.
     */
    private String generateSignature(Long userId, Long courseId,
                                     LocalDateTime completedAt, Integer score) {
        try {
            String payload = userId + "|" + courseId + "|"
                + (completedAt != null ? completedAt.toString() : "") + "|"
                + (score != null ? score : "");
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception e) {
            log.warn("Signature generation failed: {}", e.getMessage());
            return UUID.randomUUID().toString().replace("-", "");
        }
    }

    // ── Mappers ───────────────────────────────────────────────────────────

    private MandatoryAssignmentDTO toAssignmentDTO(MandatoryAssignment a) {
        return MandatoryAssignmentDTO.builder()
            .id(a.getId())
            .courseId(a.getCourse().getId())
            .courseTitle(a.getCourse().getTitle())
            .targetOrgUnit(a.getTargetOrgUnit())
            .targetRole(a.getTargetRole())
            .targetLocation(a.getTargetLocation())
            .recurrence(a.getRecurrence())
            .recurrenceAnchor(a.getRecurrenceAnchor())
            .gracePeriodDays(a.getGracePeriodDays())
            .currentCycleStart(a.getCurrentCycleStart())
            .currentCycleDue(a.getCurrentCycleDue())
            .currentCycleDeadline(a.getCurrentCycleDeadline())
            .active(a.isActive())
            .notes(a.getNotes())
            .createdAt(a.getCreatedAt())
            .build();
    }

    private MandatoryAssignmentDTO toAssignmentDTOWithCounts(MandatoryAssignment a) {
        MandatoryAssignmentDTO dto = toAssignmentDTO(a);
        dto.setCompliantCount(statusRepo.countByAssignmentIdAndStatus(a.getId(), "COMPLIANT"));
        dto.setNonCompliantCount(statusRepo.countByAssignmentIdAndStatus(a.getId(), "NON_COMPLIANT"));
        dto.setPendingCount(statusRepo.countByAssignmentIdAndStatus(a.getId(), "PENDING"));
        dto.setTotalUsersInScope(dto.getCompliantCount() + dto.getNonCompliantCount() + dto.getPendingCount());
        return dto;
    }

    public ComplianceStatusDTO toStatusDTO(ComplianceStatus cs) {
        User mgr = cs.getUser().getManagerId() != null
            ? userRepo.findById(cs.getUser().getManagerId()).orElse(null) : null;
        return ComplianceStatusDTO.builder()
            .id(cs.getId())
            .userId(cs.getUser().getId())
            .userName(cs.getUser().getFullName())
            .userEmail(cs.getUser().getEmail())
            .department(cs.getUser().getDepartment())
            .orgUnit(cs.getUser().getOrgUnit())
            .location(cs.getUser().getLocation())
            .managerName(mgr != null ? mgr.getFullName() : null)
            .assignmentId(cs.getAssignment().getId())
            .courseId(cs.getAssignment().getCourse().getId())
            .courseTitle(cs.getAssignment().getCourse().getTitle())
            .recurrence(cs.getAssignment().getRecurrence())
            .status(cs.getStatus())
            .cycleStart(cs.getCycleStart())
            .cycleDue(cs.getCycleDue())
            .cycleDeadline(cs.getCycleDeadline())
            .completedAt(cs.getCompletedAt())
            .completionScore(cs.getCompletionScore())
            .waiverNote(cs.getWaiverNote())
            .signatureToken(cs.getSignatureToken())
            .createdAt(cs.getCreatedAt())
            .build();
    }

    private static String csv(String v) {
        if (v == null) return "";
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    private static boolean isBlank(String s) { return s == null || s.isBlank(); }
}

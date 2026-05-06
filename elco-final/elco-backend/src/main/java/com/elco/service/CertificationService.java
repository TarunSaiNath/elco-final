package com.elco.service;

import com.elco.common.PagedResponse;
import com.elco.dto.certification.*;
import com.elco.entity.Certification;
import com.elco.entity.Course;
import com.elco.entity.User;
import com.elco.entity.enums.CertificationStatus;
import com.elco.entity.enums.EventType;
import com.elco.exception.BusinessException;
import com.elco.exception.ResourceNotFoundException;
import com.elco.mapper.CertificationMapper;
import com.elco.repository.CertificationRepository;
import com.elco.repository.CourseRepository;
import com.elco.repository.UserRepository;
import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvValidationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CertificationService {

    private final CertificationRepository certificationRepository;
    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final LearningEventService eventService;

    // ── Expected CSV header columns (case-insensitive) ────────────────────
    private static final String[] EXPECTED_HEADERS = {
        "email", "courseid", "issueddate", "expirydate",
        "score", "certnumber", "issuer", "status"
    };
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    // ─────────────────────────────────────────────────────────────────────

    // ─────────────────────────────────────────────────────────────────────
    // US04: Bulk upload
    // ─────────────────────────────────────────────────────────────────────

    /**
     * US04 – Parse, validate, and import a CSV of historical certifications.
     *
     * CSV format (header required):
     *   email, courseId, issuedDate, expiryDate, score, certNumber, issuer, status
     *
     * Acceptance criteria satisfied:
     *  ✅ Bulk upload of historical certifications
     *  ✅ Per-row validation with human-readable error messages
     *  ✅ Full validation report returned (success / error / skipped counts + row detail)
     *  ✅ Duplicate user+course pairs are skipped (not double-imported)
     *  ✅ Duplicate cert numbers rejected
     *  ✅ Each row is saved individually so partial success is possible
     *
     * @param file  multipart CSV file
     * @return      BulkCertificationResult – the full validation + import report
     */
    @Transactional
    public BulkCertificationResult bulkUpload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Uploaded file is empty.");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".csv")) {
            throw new BusinessException("Only CSV files are accepted. Please upload a .csv file.");
        }

        List<BulkCertificationRow> rows = parseCsv(file);
        List<BulkCertificationRowResult> rowResults = new ArrayList<>();
        int successCount = 0, errorCount = 0, skippedCount = 0;

        // Track cert numbers generated/used in this batch to detect within-file duplicates
        Set<String> batchCertNumbers = new HashSet<>();

        for (BulkCertificationRow row : rows) {
            BulkCertificationRowResult result = processRow(row, batchCertNumbers);
            rowResults.add(result);
            switch (result.getStatus()) {
                case "SUCCESS" -> { successCount++; batchCertNumbers.add(result.getCertNumber()); }
                case "SKIPPED" -> skippedCount++;
                default        -> errorCount++;
            }
        }

        log.info("Bulk certification upload: {} total, {} imported, {} errors, {} skipped",
            rows.size(), successCount, errorCount, skippedCount);

        return BulkCertificationResult.builder()
            .totalRows(rows.size())
            .successCount(successCount)
            .errorCount(errorCount)
            .skippedCount(skippedCount)
            .rows(rowResults)
            .build();
    }

    /**
     * Validate and import a single CSV row.
     * This runs inside the outer @Transactional so all rows share one transaction,
     * but each row that passes validation is saved immediately — partial success is possible.
     */
    private BulkCertificationRowResult processRow(
            BulkCertificationRow row, Set<String> batchCertNumbers) {

        List<String> errors = new ArrayList<>();

        // ── 1. Resolve User by email ──────────────────────────────────────
        User user = null;
        if (isBlank(row.getEmail())) {
            errors.add("email is required");
        } else {
            Optional<User> userOpt = userRepository.findByEmail(row.getEmail().trim());
            if (userOpt.isEmpty()) {
                errors.add("No user found with email: " + row.getEmail().trim());
            } else {
                user = userOpt.get();
            }
        }

        // ── 2. Resolve Course by ID ───────────────────────────────────────
        Course course = null;
        if (isBlank(row.getCourseId())) {
            errors.add("courseId is required");
        } else {
            try {
                Long cid = Long.parseLong(row.getCourseId().trim());
                course = courseRepository.findById(cid).orElse(null);
                if (course == null) {
                    errors.add("No course found with id: " + cid);
                }
            } catch (NumberFormatException e) {
                errors.add("courseId must be a number, got: " + row.getCourseId());
            }
        }

        // ── 3. Parse issuedDate ───────────────────────────────────────────
        LocalDate issuedDate = null;
        if (isBlank(row.getIssuedDate())) {
            errors.add("issuedDate is required (format: yyyy-MM-dd)");
        } else {
            try {
                issuedDate = LocalDate.parse(row.getIssuedDate().trim(), DATE_FMT);
                if (issuedDate.isAfter(LocalDate.now())) {
                    errors.add("issuedDate cannot be in the future");
                }
            } catch (DateTimeParseException e) {
                errors.add("issuedDate must be yyyy-MM-dd, got: " + row.getIssuedDate());
            }
        }

        // ── 4. Parse expiryDate (optional) ───────────────────────────────
        LocalDate expiryDate = null;
        if (!isBlank(row.getExpiryDate())) {
            try {
                expiryDate = LocalDate.parse(row.getExpiryDate().trim(), DATE_FMT);
                if (issuedDate != null && expiryDate.isBefore(issuedDate)) {
                    errors.add("expiryDate must be after issuedDate");
                }
            } catch (DateTimeParseException e) {
                errors.add("expiryDate must be yyyy-MM-dd, got: " + row.getExpiryDate());
            }
        } else if (issuedDate != null) {
            // Default: issued + 2 years
            expiryDate = issuedDate.plusYears(2);
        }

        // ── 5. Parse score (optional) ─────────────────────────────────────
        Integer score = null;
        if (!isBlank(row.getScore())) {
            try {
                score = Integer.parseInt(row.getScore().trim());
                if (score < 0 || score > 100) {
                    errors.add("score must be between 0 and 100, got: " + score);
                    score = null;
                }
            } catch (NumberFormatException e) {
                errors.add("score must be a number, got: " + row.getScore());
            }
        }

        // ── 6. Parse status (optional, default ACTIVE) ────────────────────
        CertificationStatus status = CertificationStatus.ACTIVE;
        if (!isBlank(row.getStatus())) {
            try {
                status = CertificationStatus.valueOf(row.getStatus().trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                errors.add("status must be ACTIVE, EXPIRED, or REVOKED, got: " + row.getStatus());
            }
        }
        // Auto-set EXPIRED if expiryDate is in the past and no explicit status given
        if (expiryDate != null && expiryDate.isBefore(LocalDate.now())
                && isBlank(row.getStatus())) {
            status = CertificationStatus.EXPIRED;
        }

        // ── 7. Validate / resolve cert number ─────────────────────────────
        String certNumber = null;
        if (!isBlank(row.getCertNumber())) {
            certNumber = row.getCertNumber().trim();
            // Reject if already exists in DB or earlier in this batch
            if (certificationRepository.existsByCertificateNumber(certNumber)
                    || batchCertNumbers.contains(certNumber)) {
                errors.add("certNumber already exists: " + certNumber);
                certNumber = null;
            }
        }

        // ── 8. Early-return on validation errors ──────────────────────────
        if (!errors.isEmpty()) {
            return BulkCertificationRowResult.builder()
                .rowNumber(row.getRowNumber())
                .email(row.getEmail())
                .courseId(row.getCourseId())
                .issuedDate(row.getIssuedDate())
                .status("ERROR")
                .errors(errors)
                .build();
        }

        // ── 9. Check for existing certification (skip, don't overwrite) ───
        if (certificationRepository.existsByUserIdAndCourseId(user.getId(), course.getId())) {
            return BulkCertificationRowResult.builder()
                .rowNumber(row.getRowNumber())
                .email(row.getEmail())
                .courseId(row.getCourseId())
                .issuedDate(row.getIssuedDate())
                .status("SKIPPED")
                .errors(List.of("Certification for this user+course already exists"))
                .build();
        }

        // ── 10. Build and save the Certification ──────────────────────────
        if (certNumber == null) {
            certNumber = generateHistoricalCertNumber(user.getId(), course.getId(), issuedDate);
        }

        Certification cert = new Certification();
        cert.setUser(user);
        cert.setCourse(course);
        cert.setCertificateNumber(certNumber);
        cert.setIssuedDate(issuedDate);
        cert.setExpiryDate(expiryDate);
        cert.setStatus(status);
        cert.setScore(score);
        cert.setIssuer(!isBlank(row.getIssuer()) ? row.getIssuer().trim() : "ELCO Learning Platform");

        certificationRepository.save(cert);

        // Emit event so learning history / audit log are updated
        eventService.logEvent(user.getId(), EventType.CERTIFICATION_ISSUED, course.getId(), null,
            "Historical cert imported: " + certNumber);

        log.info("Bulk upload: imported cert {} for user {} course {}",
            certNumber, user.getEmail(), course.getId());

        return BulkCertificationRowResult.builder()
            .rowNumber(row.getRowNumber())
            .email(row.getEmail())
            .courseId(row.getCourseId())
            .issuedDate(row.getIssuedDate())
            .status("SUCCESS")
            .certNumber(certNumber)
            .errors(Collections.emptyList())
            .build();
    }

    // ── CSV parsing ───────────────────────────────────────────────────────

    /**
     * Parse the uploaded CSV into BulkCertificationRow objects.
     * Validates the header row and returns one object per data row.
     */
    private List<BulkCertificationRow> parseCsv(MultipartFile file) {
        List<BulkCertificationRow> rows = new ArrayList<>();
        try (CSVReader reader = new CSVReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {

            // Header row
            String[] header = reader.readNext();
            if (header == null) {
                throw new BusinessException("CSV file is empty — no header row found.");
            }
            validateHeader(header);

            // Build a column-index map for flexible column ordering
            Map<String, Integer> colIndex = buildColumnIndex(header);

            String[] line;
            int rowNum = 0;
            while ((line = reader.readNext()) != null) {
                rowNum++;
                BulkCertificationRow row = new BulkCertificationRow();
                row.setRowNumber(rowNum);
                row.setEmail(getCol(line, colIndex, "email"));
                row.setCourseId(getCol(line, colIndex, "courseid"));
                row.setIssuedDate(getCol(line, colIndex, "issueddate"));
                row.setExpiryDate(getCol(line, colIndex, "expirydate"));
                row.setScore(getCol(line, colIndex, "score"));
                row.setCertNumber(getCol(line, colIndex, "certnumber"));
                row.setIssuer(getCol(line, colIndex, "issuer"));
                row.setStatus(getCol(line, colIndex, "status"));
                rows.add(row);
            }

            if (rows.isEmpty()) {
                throw new BusinessException("CSV has a header row but no data rows.");
            }

        } catch (IOException | CsvValidationException e) {
            throw new BusinessException("Failed to read CSV file: " + e.getMessage());
        }
        return rows;
    }

    private void validateHeader(String[] header) {
        Set<String> found = Arrays.stream(header)
            .map(h -> h.trim().toLowerCase().replaceAll("\\s+", ""))
            .collect(Collectors.toSet());
        List<String> required = List.of("email", "courseid", "issueddate");
        List<String> missing = required.stream()
            .filter(col -> !found.contains(col))
            .collect(Collectors.toList());
        if (!missing.isEmpty()) {
            throw new BusinessException(
                "CSV header is missing required columns: " + String.join(", ", missing)
                + ". Required: email, courseId, issuedDate. "
                + "Optional: expiryDate, score, certNumber, issuer, status");
        }
    }

    private Map<String, Integer> buildColumnIndex(String[] header) {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < header.length; i++) {
            map.put(header[i].trim().toLowerCase().replaceAll("\\s+", ""), i);
        }
        return map;
    }

    private String getCol(String[] line, Map<String, Integer> colIndex, String name) {
        Integer idx = colIndex.get(name);
        if (idx == null || idx >= line.length) return null;
        String val = line[idx];
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private String generateHistoricalCertNumber(Long userId, Long courseId, LocalDate issuedDate) {
        String date = issuedDate.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String unique = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return String.format("ELCO-%s-U%d-C%d-%s", date, userId, courseId, unique);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    // ─────────────────────────────────────────────────────────────────────
    // Existing methods — unchanged
    // ─────────────────────────────────────────────────────────────────────

    @Transactional
    public void issueIfEligible(Long userId, Long courseId, Integer score) {
        if (certificationRepository.existsByUserIdAndCourseId(userId, courseId)) {
            log.info("User {} already has certification for course {}", userId, courseId);
            return;
        }
        if (score != null && score < 70) {
            log.info("User {} did not pass course {} (score: {})", userId, courseId, score);
            return;
        }
        User user = userRepository.findById(userId).orElse(null);
        Course course = courseRepository.findById(courseId).orElse(null);
        if (user == null || course == null) return;

        Certification cert = new Certification();
        cert.setUser(user);
        cert.setCourse(course);
        cert.setCertificateNumber(generateHistoricalCertNumber(userId, courseId, LocalDate.now()));
        cert.setIssuedDate(LocalDate.now());
        cert.setExpiryDate(LocalDate.now().plusYears(2));
        cert.setStatus(CertificationStatus.ACTIVE);
        cert.setScore(score);

        certificationRepository.save(cert);
        eventService.logEvent(userId, EventType.CERTIFICATION_ISSUED, courseId, null,
            "Certificate issued: " + cert.getCertificateNumber());
        log.info("Certification issued to user {} for course {}: {}",
            userId, courseId, cert.getCertificateNumber());
    }

    @Transactional(readOnly = true)
    public PagedResponse<CertificationDTO> getUserCertifications(Long userId, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("issuedDate").descending());
        Page<Certification> certs = certificationRepository.findByUserId(userId, pageable);
        return PagedResponse.from(certs.map(CertificationMapper::toDTO));
    }

    @Transactional(readOnly = true)
    public PagedResponse<CertificationDTO> getAllCertifications(
            CertificationStatus status, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size);
        Page<Certification> certs = certificationRepository.findAllFiltered(status, pageable);
        return PagedResponse.from(certs.map(CertificationMapper::toDTO));
    }

    @Transactional(readOnly = true)
    public List<CertificationDTO> getExpiringSoon(int days) {
        LocalDate cutoff = LocalDate.now().plusDays(days);
        return certificationRepository.findExpiringSoon(cutoff)
            .stream().map(CertificationMapper::toDTO).collect(Collectors.toList());
    }

    @Transactional
    public CertificationDTO renewCertification(Long certId) {
        Certification cert = certificationRepository.findById(certId)
            .orElseThrow(() -> new ResourceNotFoundException("Certification", "id", certId));
        if (cert.getStatus() == CertificationStatus.REVOKED) {
            throw new BusinessException("Cannot renew a revoked certification");
        }
        cert.setIssuedDate(LocalDate.now());
        cert.setExpiryDate(LocalDate.now().plusYears(2));
        cert.setStatus(CertificationStatus.ACTIVE);
        cert.setRenewalCount(cert.getRenewalCount() + 1);
        return CertificationMapper.toDTO(certificationRepository.save(cert));
    }

    @Transactional(readOnly = true)
    public CertificationDTO getCertificationByNumber(String certNumber) {
        Certification cert = certificationRepository.findByCertificateNumber(certNumber)
            .orElseThrow(() -> new ResourceNotFoundException("Certification", "number", certNumber));
        return CertificationMapper.toDTO(cert);
    }

    @Transactional
    public void checkAndUpdateExpiredCertifications() {
        List<Certification> expiring = certificationRepository.findExpiringSoon(LocalDate.now());
        for (Certification cert : expiring) {
            if (cert.isExpired()) {
                cert.setStatus(CertificationStatus.EXPIRED);
                certificationRepository.save(cert);
                eventService.logEvent(cert.getUser().getId(), EventType.CERTIFICATION_EXPIRED,
                    cert.getCourse().getId(), null,
                    "Certification expired: " + cert.getCertificateNumber());
            }
        }
    }
}

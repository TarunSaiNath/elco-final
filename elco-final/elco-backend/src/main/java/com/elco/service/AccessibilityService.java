package com.elco.service;

import com.elco.dto.accessibility.AccessibilityDTOs.*;
import com.elco.dto.support.CreateCaseRequest;
import com.elco.entity.*;
import com.elco.entity.enums.*;
import com.elco.exception.ResourceNotFoundException;
import com.elco.repository.*;
import com.elco.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccessibilityService {

    private final CourseAccessibilityProfileRepository profileRepo;
    private final AlternativeFormatRepository formatRepo;
    private final CourseRepository courseRepository;
    private final SupportCaseRepository supportCaseRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    // ── US12 AC1: WCAG checks ─────────────────────────────────────────────────

    public WcagCheckResultDTO getWcagCheck(Long courseId) {
        Course course = getCourse(courseId);
        CourseAccessibilityProfile profile = profileRepo.findByCourseId(courseId)
                .orElseGet(() -> createBlankProfile(course));
        return toCheckDTO(profile);
    }

    @Transactional
    public WcagCheckResultDTO runWcagCheck(Long courseId, RunWcagCheckRequest req) {
        Course course = getCourse(courseId);
        CourseAccessibilityProfile profile = profileRepo.findByCourseId(courseId)
                .orElseGet(() -> createBlankProfile(course));

        profile.setCheckAltText(req.getCheckAltText());
        profile.setCheckCaptions(req.getCheckCaptions());
        profile.setCheckTranscript(req.getCheckTranscript());
        profile.setCheckColourContrast(req.getCheckColourContrast());
        profile.setCheckAdaptableContent(req.getCheckAdaptableContent());
        profile.setCheckKeyboardAccess(req.getCheckKeyboardAccess());
        profile.setCheckPageTitles(req.getCheckPageTitles());
        profile.setCheckLanguageDeclared(req.getCheckLanguageDeclared());
        profile.setCheckAssistiveTechCompat(req.getCheckAssistiveTechCompat());
        profile.setAuditorNotes(req.getAuditorNotes());
        profile.setLastCheckedAt(LocalDateTime.now());
        profile.setCheckedBy(currentUsername());

        recalculateScores(profile);

        auditService.log("WCAG_CHECK", "CourseAccessibilityProfile",
                String.valueOf(courseId),
                "WCAG check by " + currentUsername() + " — AA compliant: " + profile.isWcagAaCompliant());

        return toCheckDTO(profileRepo.save(profile));
    }

    public List<WcagCheckResultDTO> getAllWcagChecks() {
        return profileRepo.findAll().stream().map(this::toCheckDTO).collect(Collectors.toList());
    }

    public List<WcagCheckResultDTO> getNonCompliantCourses() {
        return profileRepo.findByWcagAaCompliantFalse()
                .stream().map(this::toCheckDTO).collect(Collectors.toList());
    }

    // ── US12 AC2: Alternative formats ────────────────────────────────────────

    public List<AlternativeFormatDTO> getFormatsForCourse(Long courseId) {
        return formatRepo.findByCourseIdAndActiveTrue(courseId)
                .stream().map(this::toFormatDTO).collect(Collectors.toList());
    }

    public List<AlternativeFormatDTO> getAllFormats(Long courseId) {
        return formatRepo.findByCourseId(courseId)
                .stream().map(this::toFormatDTO).collect(Collectors.toList());
    }

    @Transactional
    public AlternativeFormatDTO addFormat(Long courseId, AddAlternativeFormatRequest req) {
        Course course = getCourse(courseId);

        AlternativeFormat fmt = new AlternativeFormat();
        fmt.setCourse(course);
        fmt.setFormatType(req.getFormatType());
        fmt.setLabel(req.getLabel());
        fmt.setLanguage(req.getLanguage() != null ? req.getLanguage() : "en");
        fmt.setContent(req.getContent());
        fmt.setExternalUrl(req.getExternalUrl());
        fmt.setMimeType(req.getMimeType());
        fmt.setUploadedBy(currentUsername());
        fmt.setActive(true);

        if (req.getContent() != null) {
            fmt.setFileSizeBytes((long) req.getContent().getBytes().length);
        }

        AlternativeFormat saved = formatRepo.save(fmt);
        // refresh WCAG checks — if transcript/caption just added, update those checks
        refreshWcagAfterFormatAdd(courseId, req.getFormatType());

        auditService.log("ADD_ALT_FORMAT", "AlternativeFormat",
                String.valueOf(saved.getId()),
                req.getFormatType() + " added to course " + courseId + " by " + currentUsername());

        return toFormatDTO(saved);
    }

    @Transactional
    public AlternativeFormatDTO updateFormat(Long formatId, AddAlternativeFormatRequest req) {
        AlternativeFormat fmt = formatRepo.findById(formatId)
                .orElseThrow(() -> new ResourceNotFoundException("AlternativeFormat", "id", formatId));
        fmt.setLabel(req.getLabel());
        fmt.setLanguage(req.getLanguage());
        fmt.setContent(req.getContent());
        fmt.setExternalUrl(req.getExternalUrl());
        fmt.setMimeType(req.getMimeType());
        if (req.getContent() != null) {
            fmt.setFileSizeBytes((long) req.getContent().getBytes().length);
        }
        return toFormatDTO(formatRepo.save(fmt));
    }

    @Transactional
    public void deleteFormat(Long formatId) {
        AlternativeFormat fmt = formatRepo.findById(formatId)
                .orElseThrow(() -> new ResourceNotFoundException("AlternativeFormat", "id", formatId));
        fmt.setActive(false);
        formatRepo.save(fmt);
    }

    // ── US12 AC3: Accessibility support cases ────────────────────────────────

    /**
     * Creates a support case pre-tagged with the ACCESSIBILITY category
     * and the specific accessibility issue type, ensuring routing to
     * the accessibility support queue.
     */
    @Transactional
    public com.elco.dto.support.SupportCaseDTO createAccessibilityCase(
            Long userId, AccessibilityCaseRequest req) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        SupportCase sc = new SupportCase();
        sc.setUser(user);
        sc.setTitle("[ACCESSIBILITY] " + req.getTitle());

        StringBuilder desc = new StringBuilder();
        if (req.getCourseId() != null) {
            courseRepository.findById(req.getCourseId())
                    .ifPresent(c -> desc.append("Course: ").append(c.getTitle()).append("\n\n"));
        }
        if (req.getAssistiveTechnology() != null) {
            desc.append("Assistive Technology: ").append(req.getAssistiveTechnology()).append("\n");
        }
        if (req.getBrowser() != null) {
            desc.append("Browser: ").append(req.getBrowser()).append("\n");
        }
        desc.append("\n").append(req.getDescription());

        sc.setDescription(desc.toString());

        // US12 AC3: Standard accessibility issue categories + routing
        String category = resolveAccessibilityCategory(req.getIssueCategory());
        sc.setCategory(category);

        // Accessibility cases default to HIGH priority
        sc.setPriority(Priority.HIGH);
        sc.setStatus(CaseStatus.OPEN);
        sc.setCaseNumber(generateCaseNumber());
        // SLA: 2 business days for accessibility issues
        sc.setSlaDeadline(LocalDateTime.now().plusHours(48));

        SupportCase saved = supportCaseRepository.save(sc);
        auditService.log("CREATE_ACCESSIBILITY_CASE", "SupportCase",
                String.valueOf(saved.getId()),
                "Accessibility case " + saved.getCaseNumber() + " by user " + userId);

        return com.elco.mapper.SupportMapper.toDTO(saved);
    }

    // ── Platform summary ─────────────────────────────────────────────────────

    public AccessibilitySummaryDTO getSummary() {
        long totalCourses    = courseRepository.count();
        long checkedCourses  = profileRepo.count() - profileRepo.countNotChecked();
        long compliant       = profileRepo.countCompliant();
        long nonCompliant    = profileRepo.countNonCompliant();
        long notChecked      = profileRepo.countNotChecked();

        double rate = totalCourses == 0 ? 0.0 : (compliant * 100.0) / totalCourses;

        // Alt format coverage: formatType → count of courses
        Map<String, Long> coverage = new LinkedHashMap<>();
        for (Object[] row : formatRepo.countCoursesByFormatType()) {
            coverage.put(row[0].toString(), ((Number) row[1]).longValue());
        }

        // open accessibility cases
        long openCases = supportCaseRepository.findAll().stream()
                .filter(sc -> sc.getCategory() != null &&
                              sc.getCategory().startsWith("Accessibility") &&
                              (sc.getStatus() == CaseStatus.OPEN || sc.getStatus() == CaseStatus.IN_PROGRESS))
                .count();

        List<WcagCheckResultDTO> nonCompliantList = profileRepo.findByWcagAaCompliantFalse()
                .stream().limit(10).map(this::toCheckDTO).collect(Collectors.toList());

        return AccessibilitySummaryDTO.builder()
                .totalCourses((int) totalCourses)
                .checkedCourses((int) checkedCourses)
                .wcagAaCompliantCourses((int) compliant)
                .nonCompliantCourses((int) nonCompliant)
                .notCheckedCourses((int) notChecked)
                .overallComplianceRate(Math.round(rate * 10.0) / 10.0)
                .alternativeFormatCoverage(coverage)
                .openAccessibilityCases(openCases)
                .nonCompliantCoursesList(nonCompliantList)
                .build();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Course getCourse(Long courseId) {
        return courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course", "id", courseId));
    }

    private CourseAccessibilityProfile createBlankProfile(Course course) {
        CourseAccessibilityProfile p = new CourseAccessibilityProfile();
        p.setCourse(course);
        return p;
    }

    private void recalculateScores(CourseAccessibilityProfile p) {
        List<AccessibilityCheckStatus> all = Arrays.asList(
                p.getCheckAltText(), p.getCheckCaptions(), p.getCheckTranscript(),
                p.getCheckColourContrast(), p.getCheckAdaptableContent(),
                p.getCheckKeyboardAccess(), p.getCheckPageTitles(),
                p.getCheckLanguageDeclared(), p.getCheckAssistiveTechCompat()
        );

        int pass = 0, fail = 0, warn = 0;
        for (AccessibilityCheckStatus s : all) {
            if (s == null) continue;
            switch (s) {
                case PASS    -> pass++;
                case FAIL    -> fail++;
                case WARNING -> warn++;
            }
        }
        p.setPassCount(pass);
        p.setFailCount(fail);
        p.setWarningCount(warn);

        // WCAG AA compliant = all 9 checks are PASS or WARNING (no failures)
        p.setWcagAaCompliant(fail == 0 && pass > 0);

        // Determine achieved level
        if (fail == 0 && pass == 9) {
            p.setAchievedLevel(WcagLevel.AA);
        } else if (fail == 0 && pass >= 5) {
            p.setAchievedLevel(WcagLevel.A);
        } else {
            p.setAchievedLevel(null);
        }
    }

    /** Auto-update WCAG caption/transcript checks when alt formats are added. */
    @Transactional
    protected void refreshWcagAfterFormatAdd(Long courseId, AlternativeFormatType type) {
        profileRepo.findByCourseId(courseId).ifPresent(profile -> {
            if (type == AlternativeFormatType.CLOSED_CAPTIONS &&
                    profile.getCheckCaptions() == AccessibilityCheckStatus.NOT_CHECKED) {
                profile.setCheckCaptions(AccessibilityCheckStatus.PASS);
                recalculateScores(profile);
                profileRepo.save(profile);
            }
            if (type == AlternativeFormatType.TRANSCRIPT &&
                    profile.getCheckTranscript() == AccessibilityCheckStatus.NOT_CHECKED) {
                profile.setCheckTranscript(AccessibilityCheckStatus.PASS);
                recalculateScores(profile);
                profileRepo.save(profile);
            }
        });
    }

    /** Maps raw issue category strings to standardised accessibility support categories. */
    private String resolveAccessibilityCategory(String raw) {
        if (raw == null) return "Accessibility — General";
        return switch (raw.toUpperCase()) {
            case "MISSING_CAPTIONS"         -> "Accessibility — Missing Captions";
            case "MISSING_TRANSCRIPT"       -> "Accessibility — Missing Transcript";
            case "SCREEN_READER_ISSUE"      -> "Accessibility — Screen Reader Compatibility";
            case "COLOUR_CONTRAST"          -> "Accessibility — Colour Contrast";
            case "KEYBOARD_NAVIGATION"      -> "Accessibility — Keyboard Navigation";
            case "ALT_TEXT_MISSING"         -> "Accessibility — Missing Alt Text";
            case "AUDIO_DESCRIPTION"        -> "Accessibility — Audio Description";
            case "LANGUAGE_ISSUE"           -> "Accessibility — Language / Reading Level";
            default                         -> "Accessibility — " + raw;
        };
    }

    private String generateCaseNumber() {
        String date = LocalDateTime.now().format(
                java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));
        return "ACC-" + date + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    private String currentUsername() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal up) return up.getUsername();
        return "system";
    }

    // ── Mappers ───────────────────────────────────────────────────────────────

    private WcagCheckResultDTO toCheckDTO(CourseAccessibilityProfile p) {
        int total = 9;
        double pct = total == 0 ? 0.0 : Math.round((p.getPassCount() * 100.0 / total) * 10.0) / 10.0;
        return WcagCheckResultDTO.builder()
                .courseId(p.getCourse().getId())
                .courseTitle(p.getCourse().getTitle())
                .achievedLevel(p.getAchievedLevel())
                .wcagAaCompliant(p.isWcagAaCompliant())
                .passCount(p.getPassCount())
                .failCount(p.getFailCount())
                .warningCount(p.getWarningCount())
                .totalChecks(total)
                .compliancePercent(pct)
                .checkAltText(p.getCheckAltText())
                .checkCaptions(p.getCheckCaptions())
                .checkTranscript(p.getCheckTranscript())
                .checkColourContrast(p.getCheckColourContrast())
                .checkAdaptableContent(p.getCheckAdaptableContent())
                .checkKeyboardAccess(p.getCheckKeyboardAccess())
                .checkPageTitles(p.getCheckPageTitles())
                .checkLanguageDeclared(p.getCheckLanguageDeclared())
                .checkAssistiveTechCompat(p.getCheckAssistiveTechCompat())
                .lastCheckedAt(p.getLastCheckedAt())
                .checkedBy(p.getCheckedBy())
                .auditorNotes(p.getAuditorNotes())
                .build();
    }

    private AlternativeFormatDTO toFormatDTO(AlternativeFormat f) {
        return AlternativeFormatDTO.builder()
                .id(f.getId())
                .courseId(f.getCourse().getId())
                .courseTitle(f.getCourse().getTitle())
                .formatType(f.getFormatType())
                .label(f.getLabel())
                .language(f.getLanguage())
                .content(f.getContent())
                .externalUrl(f.getExternalUrl())
                .fileSizeBytes(f.getFileSizeBytes())
                .mimeType(f.getMimeType())
                .active(f.isActive())
                .uploadedBy(f.getUploadedBy())
                .createdAt(f.getCreatedAt())
                .build();
    }
}

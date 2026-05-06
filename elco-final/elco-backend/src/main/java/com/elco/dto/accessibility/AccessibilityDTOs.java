package com.elco.dto.accessibility;

import com.elco.entity.enums.AccessibilityCheckStatus;
import com.elco.entity.enums.AlternativeFormatType;
import com.elco.entity.enums.WcagLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class AccessibilityDTOs {

    // ── WCAG check result ────────────────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class WcagCheckResultDTO {
        private Long courseId;
        private String courseTitle;
        private WcagLevel achievedLevel;
        private boolean wcagAaCompliant;
        private int passCount;
        private int failCount;
        private int warningCount;
        private int totalChecks;
        private double compliancePercent;

        // Per-criterion results
        private AccessibilityCheckStatus checkAltText;
        private AccessibilityCheckStatus checkCaptions;
        private AccessibilityCheckStatus checkTranscript;
        private AccessibilityCheckStatus checkColourContrast;
        private AccessibilityCheckStatus checkAdaptableContent;
        private AccessibilityCheckStatus checkKeyboardAccess;
        private AccessibilityCheckStatus checkPageTitles;
        private AccessibilityCheckStatus checkLanguageDeclared;
        private AccessibilityCheckStatus checkAssistiveTechCompat;

        private LocalDateTime lastCheckedAt;
        private String checkedBy;
        private String auditorNotes;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RunWcagCheckRequest {
        private AccessibilityCheckStatus checkAltText;
        private AccessibilityCheckStatus checkCaptions;
        private AccessibilityCheckStatus checkTranscript;
        private AccessibilityCheckStatus checkColourContrast;
        private AccessibilityCheckStatus checkAdaptableContent;
        private AccessibilityCheckStatus checkKeyboardAccess;
        private AccessibilityCheckStatus checkPageTitles;
        private AccessibilityCheckStatus checkLanguageDeclared;
        private AccessibilityCheckStatus checkAssistiveTechCompat;
        private String auditorNotes;
    }

    // ── Alternative formats ───────────────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AlternativeFormatDTO {
        private Long id;
        private Long courseId;
        private String courseTitle;
        private AlternativeFormatType formatType;
        private String label;
        private String language;
        private String content;
        private String externalUrl;
        private Long fileSizeBytes;
        private String mimeType;
        private boolean active;
        private String uploadedBy;
        private LocalDateTime createdAt;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AddAlternativeFormatRequest {
        private AlternativeFormatType formatType;
        private String label;
        private String language;
        private String content;
        private String externalUrl;
        private String mimeType;
    }

    // ── Accessibility support cases ───────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AccessibilityCaseRequest {
        private Long courseId;
        private String issueCategory;   // e.g. "MISSING_CAPTIONS", "SCREEN_READER_ISSUE"
        private String title;
        private String description;
        private String assistiveTechnology; // e.g. "NVDA", "JAWS", "VoiceOver"
        private String browser;
    }

    // ── Platform accessibility summary ────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AccessibilitySummaryDTO {
        private int totalCourses;
        private int checkedCourses;
        private int wcagAaCompliantCourses;
        private int nonCompliantCourses;
        private int notCheckedCourses;
        private double overallComplianceRate;

        // How many courses have each alternative format type
        private Map<String, Long> alternativeFormatCoverage;

        // Courses with most issues (for prioritisation)
        private List<WcagCheckResultDTO> nonCompliantCoursesList;

        // Open accessibility support cases
        private long openAccessibilityCases;
    }
}

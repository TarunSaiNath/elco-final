package com.elco.entity;

import com.elco.entity.enums.AccessibilityCheckStatus;
import com.elco.entity.enums.WcagLevel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * US12 AC1: WCAG-aligned checks per course.
 *
 * One record per course — stores per-criterion pass/fail status,
 * overall compliance level, last-checked timestamp, and curator notes.
 *
 * WCAG 2.1 criteria covered (mapped to the most common requirements):
 *   1.1 – Text Alternatives (images have alt text)
 *   1.2 – Captions / transcripts for time-based media
 *   1.3 – Adaptable content (semantic structure)
 *   1.4 – Colour contrast ratio ≥ 4.5:1 (AA)
 *   2.1 – Keyboard accessible
 *   2.4 – Page/section titles present
 *   3.1 – Language of page declared
 *   4.1 – Compatible with assistive technologies
 */
@Entity
@Table(name = "course_accessibility_profiles",
    uniqueConstraints = @UniqueConstraint(columnNames = "course_id"))
@Getter
@Setter
@NoArgsConstructor
public class CourseAccessibilityProfile extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    /** Highest WCAG level fully achieved. Null = not evaluated. */
    @Enumerated(EnumType.STRING)
    @Column(name = "achieved_level", length = 10)
    private WcagLevel achievedLevel;

    // ── WCAG 1.x – Perceivable ───────────────────────────────────────────────
    @Enumerated(EnumType.STRING)
    @Column(name = "check_alt_text", length = 15)
    private AccessibilityCheckStatus checkAltText = AccessibilityCheckStatus.NOT_CHECKED;

    @Enumerated(EnumType.STRING)
    @Column(name = "check_captions", length = 15)
    private AccessibilityCheckStatus checkCaptions = AccessibilityCheckStatus.NOT_CHECKED;

    @Enumerated(EnumType.STRING)
    @Column(name = "check_transcript", length = 15)
    private AccessibilityCheckStatus checkTranscript = AccessibilityCheckStatus.NOT_CHECKED;

    @Enumerated(EnumType.STRING)
    @Column(name = "check_colour_contrast", length = 15)
    private AccessibilityCheckStatus checkColourContrast = AccessibilityCheckStatus.NOT_CHECKED;

    @Enumerated(EnumType.STRING)
    @Column(name = "check_adaptable_content", length = 15)
    private AccessibilityCheckStatus checkAdaptableContent = AccessibilityCheckStatus.NOT_CHECKED;

    // ── WCAG 2.x – Operable ──────────────────────────────────────────────────
    @Enumerated(EnumType.STRING)
    @Column(name = "check_keyboard_access", length = 15)
    private AccessibilityCheckStatus checkKeyboardAccess = AccessibilityCheckStatus.NOT_CHECKED;

    @Enumerated(EnumType.STRING)
    @Column(name = "check_page_titles", length = 15)
    private AccessibilityCheckStatus checkPageTitles = AccessibilityCheckStatus.NOT_CHECKED;

    // ── WCAG 3.x – Understandable ────────────────────────────────────────────
    @Enumerated(EnumType.STRING)
    @Column(name = "check_language_declared", length = 15)
    private AccessibilityCheckStatus checkLanguageDeclared = AccessibilityCheckStatus.NOT_CHECKED;

    // ── WCAG 4.x – Robust ───────────────────────────────────────────────────
    @Enumerated(EnumType.STRING)
    @Column(name = "check_assistive_tech_compat", length = 15)
    private AccessibilityCheckStatus checkAssistiveTechCompat = AccessibilityCheckStatus.NOT_CHECKED;

    // ── Overall score ────────────────────────────────────────────────────────
    /** Number of criteria that PASSED (0–9). */
    @Column(name = "pass_count")
    private int passCount = 0;

    /** Number of criteria that FAILED. */
    @Column(name = "fail_count")
    private int failCount = 0;

    /** Number of criteria with WARNING. */
    @Column(name = "warning_count")
    private int warningCount = 0;

    @Column(name = "last_checked_at")
    private LocalDateTime lastCheckedAt;

    @Column(name = "checked_by", length = 100)
    private String checkedBy;

    /** Free-text notes from the auditor / curator. */
    @Column(name = "auditor_notes", length = 2000)
    private String auditorNotes;

    /** True when all AA-mandatory checks pass. */
    @Column(name = "wcag_aa_compliant")
    private boolean wcagAaCompliant = false;
}

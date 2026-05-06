package com.elco.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * US07 – Immutable snapshot of a course taken every time the course is
 * saved (create or update).  Enables version history, diff display, and rollback.
 *
 * Acceptance criteria:
 *   ✅ "Version history with diffs and rollback"
 *
 * One row per save event.  The versionNumber column is a human-readable
 * counter (1, 2, 3 …) scoped per course.
 */
@Entity
@Table(name = "course_versions", indexes = {
    @Index(name = "idx_cv_course", columnList = "course_id"),
    @Index(name = "idx_cv_number", columnList = "course_id, version_number")
})
@Getter
@Setter
@NoArgsConstructor
public class CourseVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The course this snapshot belongs to */
    @Column(name = "course_id", nullable = false)
    private Long courseId;

    /** 1-based counter, incremented per course (not global) */
    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    /** The status of the course at save time */
    @Column(name = "status", length = 20)
    private String status;

    /** Full snapshot of the course title */
    @Column(name = "title", length = 200)
    private String title;

    /** Full snapshot of the course description */
    @Column(name = "description", length = 2000)
    private String description;

    @Column(name = "category", length = 100)
    private String category;

    @Column(name = "duration_hours")
    private Integer durationHours;

    @Column(name = "content_url", length = 500)
    private String contentUrl;

    /** Comma-separated skill names at save time */
    @Column(name = "skills_taught", length = 500)
    private String skillsTaught;

    /**
     * Human-readable diff vs the immediately previous version.
     * Format: "title: 'old' → 'new'\ndescription changed\n..."
     * Computed at save time and stored so it can be displayed instantly.
     */
    @Column(name = "diff_summary", length = 2000)
    private String diffSummary;

    /** Username of the person who triggered this save */
    @Column(name = "saved_by", length = 50)
    private String savedBy;

    /** Optional human note attached to this version ("Added GDPR module") */
    @Column(name = "change_note", length = 500)
    private String changeNote;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}

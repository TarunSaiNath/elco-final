package com.elco.entity;

import com.elco.entity.enums.CourseStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "courses")
@Getter
@Setter
@NoArgsConstructor
public class Course extends BaseEntity {

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", length = 2000)
    private String description;

    @Column(name = "category", length = 100)
    private String category;

    @Column(name = "duration_hours")
    private Integer durationHours;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CourseStatus status = CourseStatus.DRAFT;

    @Column(name = "cost", precision = 10, scale = 2)
    private BigDecimal cost = BigDecimal.ZERO;

    @Column(name = "is_mandatory")
    private boolean mandatory = false;

    @Column(name = "mandatory_for_roles", length = 500)
    private String mandatoryForRoles;

    @Column(name = "version", length = 20)
    private String version = "1.0";

    @Column(name = "thumbnail_url", length = 500)
    private String thumbnailUrl;

    @Column(name = "content_url", length = 500)
    private String contentUrl;

    @Column(name = "modality", length = 30)
    private String modality = "SELF_PACED";

    @Column(name = "level", length = 30)
    private String level = "BEGINNER";

    @Column(name = "prerequisites", length = 1000)
    private String prerequisites;

    @Column(name = "rating")
    private Double rating = 0.0;

    @Column(name = "rating_count")
    private int ratingCount = 0;

    @Column(name = "has_certification")
    private boolean hasCertification = false;

    // ── US07: Review workflow fields ──────────────────────────────────────
    /**
     * Notes left by the reviewer when approving or rejecting a course.
     * Returned to the curator so they know what to fix.
     * Acceptance criterion: "Draft → Review → Publish workflow with role-based approvals"
     */
    @Column(name = "review_notes", length = 1000)
    private String reviewNotes;

    /**
     * Username of the reviewer who last approved or rejected this course.
     */
    @Column(name = "reviewed_by", length = 50)
    private String reviewedBy;

    // ── US07: Deprecation policy ──────────────────────────────────────────
    /**
     * Date after which the DeprecationJob will automatically archive this course.
     * Null means "no scheduled end-of-life".
     * Acceptance criterion: "Deprecation policy that auto-unpublishes at end-of-life"
     */
    @Column(name = "end_of_life_date")
    private LocalDate endOfLifeDate;
    // ─────────────────────────────────────────────────────────────────────

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instructor_id")
    private User instructor;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "course_skills",
        joinColumns = @JoinColumn(name = "course_id"),
        inverseJoinColumns = @JoinColumn(name = "skill_id")
    )
    private Set<Skill> skillsTaught = new HashSet<>();
}

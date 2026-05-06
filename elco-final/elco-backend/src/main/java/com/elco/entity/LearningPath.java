package com.elco.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "learning_paths")
@Getter
@Setter
@NoArgsConstructor
public class LearningPath extends BaseEntity {

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "target_role", length = 100)
    private String targetRole;

    @Column(name = "estimated_hours")
    private Integer estimatedHours;

    @Column(name = "is_active")
    private boolean active = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")
    private User createdByUser;

    // ── US03: manager approval fields ────────────────────────────────────
    /**
     * Approval state: DRAFT | PENDING_REVIEW | APPROVED | REJECTED
     * Satisfies: "Managers can add/approve items; changes are versioned"
     */
    @Column(name = "approval_status", length = 20)
    private String approvalStatus = "DRAFT";

    /** The manager/admin who last approved or rejected this path */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_user_id")
    private User approvedByUser;

    /**
     * Monotonically increasing version counter.
     * Incremented every time items are changed after approval.
     */
    @Column(name = "path_version")
    private int pathVersion = 1;

    /**
     * Optional due date for employees to complete this path.
     * Satisfies: "Progress bar shows % completion and deadlines"
     */
    @Column(name = "deadline")
    private LocalDate deadline;
    // ─────────────────────────────────────────────────────────────────────

    @OneToMany(mappedBy = "learningPath", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orderIndex ASC")
    private List<LearningPathItem> items = new ArrayList<>();
}

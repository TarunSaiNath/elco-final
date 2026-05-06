package com.elco.dto.learningpath;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LearningPathDTO {

    private Long id;
    private String name;
    private String description;
    private String targetRole;
    private Integer estimatedHours;
    private boolean active;
    private String createdByName;
    private List<LearningPathItemDTO> items;
    private LocalDateTime createdAt;

    // ── US03: new fields ──────────────────────────────────────────────────
    /** DRAFT | PENDING_REVIEW | APPROVED | REJECTED */
    private String approvalStatus;
    /** Name of the manager/admin who approved or rejected */
    private String approvedByName;
    /** Monotonically increasing version counter */
    private int pathVersion;
    /**
     * Optional completion deadline for the learner.
     * Used to compute days-remaining in the progress bar.
     */
    private LocalDate deadline;
    /**
     * Completion percentage for the calling user (0–100).
     * Calculated server-side based on their enrollments vs path items.
     */
    private Double completionPercentage;
    /** How many items the calling user has completed */
    private int completedItemCount;
    // ─────────────────────────────────────────────────────────────────────
}

package com.elco.mapper;

import com.elco.dto.learningpath.LearningPathDTO;
import com.elco.dto.learningpath.LearningPathItemDTO;
import com.elco.entity.LearningPath;
import com.elco.entity.LearningPathItem;

import java.util.stream.Collectors;

public class LearningPathMapper {

    /**
     * Basic mapping without per-user completion data.
     * Used in admin/instructor views where no userId context is available.
     */
    public static LearningPathDTO toDTO(LearningPath lp) {
        return toDTO(lp, null, 0);
    }

    /**
     * US03: Full mapping that includes per-user completion percentage and
     * completed item count so the frontend progress bar is accurate.
     *
     * @param lp               the learning path entity
     * @param completionPct    0.0–100.0 percentage of items completed by the calling user
     * @param completedItems   number of items the calling user has completed
     */
    public static LearningPathDTO toDTO(LearningPath lp, Double completionPct, int completedItems) {
        if (lp == null) return null;

        return LearningPathDTO.builder()
                .id(lp.getId())
                .name(lp.getName())
                .description(lp.getDescription())
                .targetRole(lp.getTargetRole())
                .estimatedHours(lp.getEstimatedHours())
                .active(lp.isActive())
                .createdByName(lp.getCreatedByUser() != null ? lp.getCreatedByUser().getFullName() : null)
                .items(lp.getItems().stream().map(LearningPathMapper::toItemDTO).collect(Collectors.toList()))
                .createdAt(lp.getCreatedAt())
                // ── US03 new fields ──────────────────────────────────────
                .approvalStatus(lp.getApprovalStatus())
                .approvedByName(lp.getApprovedByUser() != null ? lp.getApprovedByUser().getFullName() : null)
                .pathVersion(lp.getPathVersion())
                .deadline(lp.getDeadline())
                .completionPercentage(completionPct)
                .completedItemCount(completedItems)
                // ─────────────────────────────────────────────────────────
                .build();
    }

    public static LearningPathItemDTO toItemDTO(LearningPathItem item) {
        if (item == null) return null;

        return LearningPathItemDTO.builder()
                .id(item.getId())
                .orderIndex(item.getOrderIndex())
                .mandatory(item.isMandatory())
                .course(CourseMapper.toDTO(item.getCourse()))
                .build();
    }

    private LearningPathMapper() {}
}

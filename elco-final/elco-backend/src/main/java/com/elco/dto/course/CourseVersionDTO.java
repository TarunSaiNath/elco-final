package com.elco.dto.course;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * US07 – A single entry in the version history of a course.
 * Acceptance criterion: "Version history with diffs and rollback"
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseVersionDTO {
    private Long id;
    private Long courseId;
    private int versionNumber;
    private String status;
    private String title;
    private String description;
    private String category;
    private Integer durationHours;
    private String contentUrl;
    private String skillsTaught;
    /** Human-readable diff vs the previous version ("title: 'A' → 'B'") */
    private String diffSummary;
    private String savedBy;
    private String changeNote;
    private LocalDateTime createdAt;
}

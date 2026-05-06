package com.elco.dto.course;

import lombok.Data;

/**
 * US07 – Request body for the reviewer's approve or reject action.
 * Acceptance criterion: "Draft → Review → Publish workflow with role-based approvals"
 */
@Data
public class ReviewCourseRequest {
    /**
     * true  → approved (status moves to PUBLISHED)
     * false → rejected (status moves back to DRAFT)
     */
    private boolean approved;

    /** Notes explaining what was approved or what the curator needs to fix */
    private String reviewNotes;
}

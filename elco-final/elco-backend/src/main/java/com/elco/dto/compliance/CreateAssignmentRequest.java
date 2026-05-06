package com.elco.dto.compliance;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/** US05 – Request body for creating a new mandatory assignment */
@Data
public class CreateAssignmentRequest {
    @NotNull(message = "courseId is required")
    private Long courseId;

    private String targetOrgUnit;
    private String targetRole;
    private String targetLocation;

    /** NONE | ANNUAL | QUARTERLY — defaults to ANNUAL */
    private String recurrence = "ANNUAL";

    @Min(0) private int gracePeriodDays = 14;

    private LocalDate recurrenceAnchor;   // defaults to today
    private String notes;
}

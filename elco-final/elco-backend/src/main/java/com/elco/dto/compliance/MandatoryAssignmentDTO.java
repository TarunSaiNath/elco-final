package com.elco.dto.compliance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** US05 – DTO for a mandatory assignment rule */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class MandatoryAssignmentDTO {
    private Long id;
    private Long courseId;
    private String courseTitle;
    private String targetOrgUnit;
    private String targetRole;
    private String targetLocation;
    private String recurrence;
    private LocalDate recurrenceAnchor;
    private int gracePeriodDays;
    private LocalDate currentCycleStart;
    private LocalDate currentCycleDue;
    private LocalDate currentCycleDeadline;
    private boolean active;
    private String notes;
    private LocalDateTime createdAt;
    // Compliance summary (populated on list endpoints)
    private long totalUsersInScope;
    private long compliantCount;
    private long nonCompliantCount;
    private long pendingCount;
}

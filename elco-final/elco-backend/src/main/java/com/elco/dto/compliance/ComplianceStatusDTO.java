package com.elco.dto.compliance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** US05 – Per-user compliance status for a given assignment */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class ComplianceStatusDTO {
    private Long id;
    private Long userId;
    private String userName;
    private String userEmail;
    private String department;
    private String orgUnit;
    private String location;
    private String managerName;

    private Long assignmentId;
    private Long courseId;
    private String courseTitle;
    private String recurrence;

    private String status;           // PENDING | COMPLIANT | NON_COMPLIANT | WAIVED
    private LocalDate cycleStart;
    private LocalDate cycleDue;
    private LocalDate cycleDeadline;
    private LocalDateTime completedAt;
    private Integer completionScore;
    private String waiverNote;
    private String signatureToken;   // for audit export
    private LocalDateTime createdAt;
}

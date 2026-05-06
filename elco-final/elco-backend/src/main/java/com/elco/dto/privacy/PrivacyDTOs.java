package com.elco.dto.privacy;

import com.elco.entity.enums.DataType;
import com.elco.entity.enums.DsrStatus;
import com.elco.entity.enums.DsrType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

// ─── Retention Policy DTOs ────────────────────────────────────────────────────

class RetentionPolicyDTO {
    // declared below as public static classes to stay in one file
}

public class PrivacyDTOs {

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RetentionPolicyDTO {
        private Long id;
        private DataType dataType;
        private int retentionDays;
        private boolean autoPurgeEnabled;
        private String description;
        private LocalDateTime lastPurgeRunAt;
        private Long lastPurgeCount;
        private String updatedByName;
        private LocalDateTime updatedAt;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class UpdateRetentionPolicyRequest {
        private int retentionDays;
        private boolean autoPurgeEnabled;
        private String description;
    }

    // ─── DSR DTOs ────────────────────────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class DsrDTO {
        private Long id;
        private Long subjectUserId;
        private String subjectEmail;
        private String subjectName;
        private DsrType requestType;
        private DsrStatus status;
        private String reason;
        private String resolutionNotes;
        private boolean legalHold;
        private String processedBy;
        private LocalDateTime submittedAt;
        private LocalDateTime processedAt;
        private LocalDateTime dueDate;
        private boolean overdue;
        /** Only populated for ACCESS requests when completed. */
        private String exportedData;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CreateDsrRequest {
        private Long subjectUserId;
        private DsrType requestType;
        private String reason;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ProcessDsrRequest {
        private DsrStatus status;
        private String resolutionNotes;
    }

    // ─── Breach Alert DTOs ───────────────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class BreachAlertDTO {
        private Long id;
        private DataType dataType;
        private long recordCount;
        private int policyRetentionDays;
        private LocalDateTime oldestRecordDate;
        private String description;
        private boolean resolved;
        private LocalDateTime resolvedAt;
        private String resolvedBy;
        private String resolutionAction;
        private LocalDateTime createdAt;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ResolveBreachRequest {
        private String resolutionAction;
    }

    // ─── Privacy Dashboard ───────────────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PrivacyDashboardDTO {
        private int totalPolicies;
        private int autoPurgeEnabledCount;
        private long openDsrCount;
        private long overdueDsrCount;
        private long unresolvedBreachCount;
        private long usersOnLegalHold;
        private List<RetentionPolicyDTO> policies;
        private List<BreachAlertDTO> activeBreaches;
        private List<DsrDTO> recentDsrs;
    }

    // ─── Purge Report ────────────────────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PurgeReportDTO {
        private DataType dataType;
        private int retentionDays;
        private long recordsEligible;
        private long recordsPurged;
        private boolean dryRun;
        private String message;
        private LocalDateTime runAt;
    }
}

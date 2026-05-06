package com.elco.dto.compliance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * US05 – Non-compliance dashboard data grouped by org/manager.
 * Acceptance criterion: "Non-compliance dashboards by org/manager"
 */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class NonComplianceSummaryDTO {

    // ── Platform totals ───────────────────────────────────────────────────
    private long totalAssignments;
    private long totalUsersInScope;
    private long compliantCount;
    private long nonCompliantCount;
    private long pendingCount;
    private double overallComplianceRate;

    // ── By org unit ───────────────────────────────────────────────────────
    private List<OrgGroupDTO> byOrgUnit;

    // ── By manager ────────────────────────────────────────────────────────
    private List<ManagerGroupDTO> byManager;

    // ── Individual non-compliant records ──────────────────────────────────
    private List<ComplianceStatusDTO> nonCompliantRecords;

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class OrgGroupDTO {
        private String orgUnit;
        private long total;
        private long compliant;
        private long nonCompliant;
        private long pending;
        private double complianceRate;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ManagerGroupDTO {
        private Long managerId;
        private String managerName;
        private long total;
        private long compliant;
        private long nonCompliant;
        private long pending;
        private double complianceRate;
    }
}

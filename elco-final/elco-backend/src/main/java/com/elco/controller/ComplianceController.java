package com.elco.controller;

import com.elco.common.ApiResponse;
import com.elco.common.PagedResponse;
import com.elco.dto.compliance.*;
import com.elco.security.UserPrincipal;
import com.elco.service.ComplianceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/compliance")
@RequiredArgsConstructor
@Tag(name = "Compliance", description = "Mandatory training assignments, recurrence, dashboards, and audit export (US05)")
@SecurityRequirement(name = "bearerAuth")
public class ComplianceController {

    private final ComplianceService complianceService;

    // ── Assignment management ─────────────────────────────────────────────

    @GetMapping("/assignments")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "List all active mandatory assignments (US05)")
    public ResponseEntity<ApiResponse<List<MandatoryAssignmentDTO>>> listAssignments() {
        return ResponseEntity.ok(ApiResponse.success(complianceService.getAllAssignments()));
    }

    @GetMapping("/assignments/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "Get one mandatory assignment with compliance counts (US05)")
    public ResponseEntity<ApiResponse<MandatoryAssignmentDTO>> getAssignment(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(complianceService.getAssignment(id)));
    }

    @PostMapping("/assignments")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(
        summary     = "Create a mandatory assignment with recurrence + grace period (US05)",
        description = """
            Creates a mandatory course assignment for a targeted scope (org unit, role, location).
            
            recurrence: NONE | ANNUAL | QUARTERLY
            gracePeriodDays: days after cycleDue before users are marked NON_COMPLIANT (default 14)
            recurrenceAnchor: start date of first cycle (defaults to today)
            """
    )
    public ResponseEntity<ApiResponse<MandatoryAssignmentDTO>> create(
            @Valid @RequestBody CreateAssignmentRequest req) {
        MandatoryAssignmentDTO created = complianceService.createAssignment(req);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success("Mandatory assignment created", created));
    }

    @DeleteMapping("/assignments/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Deactivate a mandatory assignment (US05)")
    public ResponseEntity<ApiResponse<MandatoryAssignmentDTO>> deactivate(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Assignment deactivated",
            complianceService.deactivate(id)));
    }

    // ── Non-compliance dashboard ──────────────────────────────────────────

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(
        summary = "Non-compliance dashboard — aggregated by org unit and manager (US05)",
        description = "Returns platform-wide compliance counts + breakdown by org unit + breakdown by manager + list of all non-compliant records"
    )
    public ResponseEntity<ApiResponse<NonComplianceSummaryDTO>> getDashboard() {
        return ResponseEntity.ok(ApiResponse.success(complianceService.getNonComplianceSummary()));
    }

    @GetMapping("/records")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "Paginated compliance records with optional status/org filter (US05)")
    public ResponseEntity<ApiResponse<PagedResponse<ComplianceStatusDTO>>> getRecords(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String orgUnit,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(ApiResponse.success(
            complianceService.getComplianceRecords(status, orgUnit, page, size)));
    }

    @GetMapping("/my-team")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "My team's compliance status (US05)")
    public ResponseEntity<ApiResponse<List<ComplianceStatusDTO>>> myTeam(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(ApiResponse.success(
            complianceService.getMyTeamCompliance(principal.getId(), status)));
    }

    @GetMapping("/my")
    @Operation(summary = "My own compliance status across all assignments (US05)")
    public ResponseEntity<ApiResponse<List<ComplianceStatusDTO>>> myCompliance(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success(
            complianceService.getUserCompliance(principal.getId())));
    }

    @GetMapping("/user/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE', 'MANAGER')")
    @Operation(summary = "Compliance status for a specific user (US05)")
    public ResponseEntity<ApiResponse<List<ComplianceStatusDTO>>> userCompliance(
            @PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponse.success(
            complianceService.getUserCompliance(userId)));
    }

    @PutMapping("/records/{statusId}/waive")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "Waive a non-compliance record (US05)")
    public ResponseEntity<ApiResponse<ComplianceStatusDTO>> waive(
            @PathVariable Long statusId,
            @RequestBody Map<String, String> body) {
        String note = body.getOrDefault("note", "Waived by admin");
        return ResponseEntity.ok(ApiResponse.success("Record waived",
            complianceService.waive(statusId, note)));
    }

    // ── Audit export with digital signatures ─────────────────────────────

    @GetMapping("/export/completion-log")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(
        summary = "Export signed completion log as CSV for audits (US05)",
        description = """
            Downloads a CSV of all COMPLIANT records for a given org unit (or all orgs).
            Each row contains a SHA-256 signatureToken computed from (userId|courseId|completedAt|score).
            Auditors can re-compute the token to verify the record has not been tampered with.
            
            Acceptance criterion: "Exportable completion logs with digital signatures for audits"
            """
    )
    public ResponseEntity<byte[]> exportCompletionLog(
            @RequestParam(required = false) String orgUnit) {
        byte[] csv = complianceService.exportCompletionLogCsv(orgUnit);
        String filename = "compliance-completion-log"
            + (orgUnit != null ? "-" + orgUnit.replaceAll("\\s+", "_") : "")
            + "-" + java.time.LocalDate.now() + ".csv";
        return ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=" + filename)
            .contentType(MediaType.parseMediaType("text/csv"))
            .body(csv);
    }
}

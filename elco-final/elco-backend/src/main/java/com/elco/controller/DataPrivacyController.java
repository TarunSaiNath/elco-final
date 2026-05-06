package com.elco.controller;

import com.elco.common.ApiResponse;
import com.elco.common.PagedResponse;
import com.elco.dto.privacy.PrivacyDTOs.*;
import com.elco.entity.enums.DataType;
import com.elco.entity.enums.DsrStatus;
import com.elco.entity.enums.DsrType;
import com.elco.security.UserPrincipal;
import com.elco.service.DataPrivacyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/privacy")
@RequiredArgsConstructor
@Tag(name = "Data Privacy & Retention", description = "US16 — retention policies, DSRs, breach alerts")
@SecurityRequirement(name = "bearerAuth")
public class DataPrivacyController {

    private final DataPrivacyService privacyService;

    // ── Dashboard ─────────────────────────────────────────────────────────────

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "Privacy & retention overview dashboard (US16)")
    public ResponseEntity<ApiResponse<PrivacyDashboardDTO>> getDashboard() {
        return ResponseEntity.ok(ApiResponse.success(privacyService.getDashboard()));
    }

    // ── US16 AC1: Retention Policies ─────────────────────────────────────────

    @GetMapping("/policies")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "List all retention policies (US16 AC1)")
    public ResponseEntity<ApiResponse<List<RetentionPolicyDTO>>> getPolicies() {
        return ResponseEntity.ok(ApiResponse.success(privacyService.getAllPolicies()));
    }

    @PutMapping("/policies/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update a retention policy — set days and auto-purge flag (US16 AC1)")
    public ResponseEntity<ApiResponse<RetentionPolicyDTO>> updatePolicy(
            @PathVariable Long id,
            @RequestBody UpdateRetentionPolicyRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Policy updated", privacyService.updatePolicy(id, req)));
    }

    @PostMapping("/policies/{dataType}/purge")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Run retention purge for a data type — supports dry-run (US16 AC1)")
    public ResponseEntity<ApiResponse<PurgeReportDTO>> runPurge(
            @PathVariable DataType dataType,
            @RequestParam(defaultValue = "true") boolean dryRun) {
        return ResponseEntity.ok(ApiResponse.success(privacyService.runPurge(dataType, dryRun)));
    }

    // ── US16 AC2: Data Subject Requests ──────────────────────────────────────

    @GetMapping("/dsr")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "List all Data Subject Requests (US16 AC2)")
    public ResponseEntity<ApiResponse<PagedResponse<DsrDTO>>> getDsrs(
            @RequestParam(required = false) DsrStatus status,
            @RequestParam(required = false) DsrType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                PagedResponse.from(privacyService.getDsrs(status, type, page, size))));
    }

    @GetMapping("/dsr/my")
    @Operation(summary = "Logged-in user views their own DSRs (US16 AC2)")
    public ResponseEntity<ApiResponse<List<DsrDTO>>> getMyDsrs(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success(privacyService.getMyDsrs(principal.getId())));
    }

    @GetMapping("/dsr/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "Get a single DSR by ID (US16 AC2)")
    public ResponseEntity<ApiResponse<DsrDTO>> getDsr(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(privacyService.getDsr(id)));
    }

    @PostMapping("/dsr")
    @Operation(summary = "Submit a Data Subject Request — access or erasure (US16 AC2)")
    public ResponseEntity<ApiResponse<DsrDTO>> createDsr(
            @RequestBody CreateDsrRequest req,
            @AuthenticationPrincipal UserPrincipal principal) {
        // If user submits for themselves, enforce correct user ID
        if (req.getSubjectUserId() == null) req.setSubjectUserId(principal.getId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("DSR submitted", privacyService.createDsr(req)));
    }

    @PutMapping("/dsr/{id}/process")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "Process a DSR — approve/reject, runs access export or erasure (US16 AC2)")
    public ResponseEntity<ApiResponse<DsrDTO>> processDsr(
            @PathVariable Long id,
            @RequestBody ProcessDsrRequest req) {
        return ResponseEntity.ok(ApiResponse.success("DSR processed", privacyService.processDsr(id, req)));
    }

    @PutMapping("/dsr/{id}/legal-hold")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Set or release legal hold on a DSR subject (US16 AC2)")
    public ResponseEntity<ApiResponse<DsrDTO>> setLegalHold(
            @PathVariable Long id,
            @RequestParam boolean hold) {
        return ResponseEntity.ok(ApiResponse.success(
                hold ? "Legal hold applied" : "Legal hold released",
                privacyService.setLegalHold(id, hold)));
    }

    // ── US16 AC3: Breach Alerts ───────────────────────────────────────────────

    @GetMapping("/breaches")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "Get all unresolved retention breach alerts (US16 AC3)")
    public ResponseEntity<ApiResponse<List<BreachAlertDTO>>> getBreaches() {
        return ResponseEntity.ok(ApiResponse.success(privacyService.getActiveBreaches()));
    }

    @PutMapping("/breaches/{id}/resolve")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "Mark a breach alert as resolved (US16 AC3)")
    public ResponseEntity<ApiResponse<BreachAlertDTO>> resolveAlert(
            @PathVariable Long id,
            @RequestBody ResolveBreachRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Alert resolved", privacyService.resolveAlert(id, req)));
    }

    @PostMapping("/breaches/check")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Manually trigger breach detection scan (US16 AC3)")
    public ResponseEntity<ApiResponse<Void>> triggerBreachCheck() {
        privacyService.checkRetentionBreaches();
        return ResponseEntity.ok(ApiResponse.success("Breach check completed", null));
    }
}

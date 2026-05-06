package com.elco.controller;

import com.elco.common.ApiResponse;
import com.elco.common.PagedResponse;
import com.elco.dto.support.CreateCaseRequest;
import com.elco.dto.support.SupportCaseDTO;
import com.elco.entity.enums.CaseStatus;
import com.elco.security.UserPrincipal;
import com.elco.service.SupportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/support")
@RequiredArgsConstructor
@Tag(name = "Support", description = "Support case management (US11)")
@SecurityRequirement(name = "bearerAuth")
public class SupportController {

    private final SupportService supportService;

    @PostMapping
    @Operation(summary = "Create a support case (US11)")
    public ResponseEntity<ApiResponse<SupportCaseDTO>> createCase(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateCaseRequest req) {
        SupportCaseDTO sc = supportService.createCase(principal.getId(), req);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Support case created", sc));
    }

    @GetMapping("/my")
    @Operation(summary = "Get my support cases")
    public ResponseEntity<ApiResponse<PagedResponse<SupportCaseDTO>>> getMyCases(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                supportService.getUserCases(principal.getId(), page, size)));
    }

    @GetMapping("/team")
    @PreAuthorize("hasRole('MANAGER')")
    @Operation(summary = "Get support cases raised by my team (Manager)")
    public ResponseEntity<ApiResponse<PagedResponse<SupportCaseDTO>>> getTeamCases(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) CaseStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                supportService.getTeamCases(principal.getId(), status, page, size)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get support case by ID")
    public ResponseEntity<ApiResponse<SupportCaseDTO>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(supportService.getCaseById(id)));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Get support cases (Admin all, Manager team)")
    public ResponseEntity<ApiResponse<PagedResponse<SupportCaseDTO>>> getAll(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) CaseStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        boolean admin = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return ResponseEntity.ok(ApiResponse.success(admin
                ? supportService.getAllCases(status, page, size)
                : supportService.getTeamCases(principal.getId(), status, page, size)));
    }

    @PostMapping("/{id}/comments")
    @Operation(summary = "Add a comment to a case")
    public ResponseEntity<ApiResponse<SupportCaseDTO>> addComment(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, Object> req) {
        String content = (String) req.get("content");
        boolean internal = req.get("internal") != null && (boolean) req.get("internal");
        return ResponseEntity.ok(ApiResponse.success("Comment added",
                supportService.addComment(id, principal.getId(), content, internal)));
    }

    @PutMapping("/{id}/resolve")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Resolve a support case (Admin)")
    public ResponseEntity<ApiResponse<SupportCaseDTO>> resolve(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, String> req) {
        return ResponseEntity.ok(ApiResponse.success("Case resolved",
                supportService.resolveCase(id, req.get("resolutionNotes"), principal.getId())));
    }

    @PutMapping("/{id}/assign/{assigneeId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Assign case to agent (Admin)")
    public ResponseEntity<ApiResponse<SupportCaseDTO>> assign(
            @PathVariable Long id,
            @PathVariable Long assigneeId) {
        return ResponseEntity.ok(ApiResponse.success("Case assigned",
                supportService.assignCase(id, assigneeId)));
    }
}

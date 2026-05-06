package com.elco.controller;

import com.elco.common.ApiResponse;
import com.elco.common.PagedResponse;
import com.elco.dto.learningpath.CreateLearningPathRequest;
import com.elco.dto.learningpath.LearningPathDTO;
import com.elco.security.UserPrincipal;
import com.elco.service.LearningPathService;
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

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/learning-paths")
@RequiredArgsConstructor
@Tag(name = "Learning Paths", description = "Learning path management (US03)")
@SecurityRequirement(name = "bearerAuth")
public class LearningPathController {

    private final LearningPathService learningPathService;

    @GetMapping
    @Operation(summary = "Get all active learning paths with my completion data (US03)")
    public ResponseEntity<ApiResponse<List<LearningPathDTO>>> getAll(
            @AuthenticationPrincipal UserPrincipal principal) {
        // US03: return per-user completion enriched list
        return ResponseEntity.ok(ApiResponse.success(
                learningPathService.getAllActiveForUser(principal.getId())));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get learning path by ID")
    public ResponseEntity<ApiResponse<LearningPathDTO>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(learningPathService.getById(id)));
    }

    @GetMapping("/role/{role}")
    @Operation(summary = "Get learning paths for a specific role")
    public ResponseEntity<ApiResponse<List<LearningPathDTO>>> getByRole(@PathVariable String role) {
        return ResponseEntity.ok(ApiResponse.success(learningPathService.getByRole(role)));
    }

    @GetMapping("/recommended")
    @Operation(summary = "Get recommended learning paths based on my skill gaps (US03)")
    public ResponseEntity<ApiResponse<List<LearningPathDTO>>> getRecommended(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success(
                learningPathService.getRecommendedForUser(principal.getId())));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Create a learning path")
    public ResponseEntity<ApiResponse<LearningPathDTO>> create(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateLearningPathRequest req) {
        LearningPathDTO lp = learningPathService.create(principal.getId(), req);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Learning path created", lp));
    }

    /**
     * US03: Manager/instructor submits a path for approval review.
     */
    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR', 'MANAGER')")
    @Operation(summary = "Submit learning path for approval (US03)")
    public ResponseEntity<ApiResponse<LearningPathDTO>> submit(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success("Submitted for approval",
                learningPathService.submitForApproval(id, principal.getId())));
    }

    /**
     * US03: Admin/manager approves a submitted learning path.
     */
    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Approve a submitted learning path (US03)")
    public ResponseEntity<ApiResponse<LearningPathDTO>> approve(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success("Learning path approved",
                learningPathService.approve(id, principal.getId())));
    }

    /**
     * US03: Admin/manager rejects a submitted learning path.
     */
    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Reject a submitted learning path (US03)")
    public ResponseEntity<ApiResponse<LearningPathDTO>> reject(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success("Learning path rejected",
                learningPathService.reject(id, principal.getId())));
    }

    /**
     * US03: Update the course items of an existing path.
     * Bumps version and resets approval to DRAFT.
     */
    @PutMapping("/{id}/items")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR', 'MANAGER')")
    @Operation(summary = "Update learning path items — bumps version (US03)")
    public ResponseEntity<ApiResponse<LearningPathDTO>> updateItems(
            @PathVariable Long id,
            @RequestBody Map<String, List<Long>> body) {
        List<Long> courseIds = body.get("courseIds");
        if (courseIds == null || courseIds.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("courseIds list is required"));
        }
        return ResponseEntity.ok(ApiResponse.success("Items updated",
                learningPathService.updateItems(id, courseIds)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Deactivate a learning path")
    public ResponseEntity<ApiResponse<LearningPathDTO>> deactivate(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Learning path deactivated",
                learningPathService.deactivate(id)));
    }
}

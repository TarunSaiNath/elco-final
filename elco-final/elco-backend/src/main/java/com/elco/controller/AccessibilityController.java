package com.elco.controller;

import com.elco.common.ApiResponse;
import com.elco.dto.accessibility.AccessibilityDTOs.*;
import com.elco.dto.support.SupportCaseDTO;
import com.elco.security.UserPrincipal;
import com.elco.service.AccessibilityService;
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
@RequestMapping("/api/accessibility")
@RequiredArgsConstructor
@Tag(name = "Accessibility", description = "US12 — WCAG checks, alternative formats, accessibility support")
@SecurityRequirement(name = "bearerAuth")
public class AccessibilityController {

    private final AccessibilityService accessibilityService;

    // ── Platform summary ─────────────────────────────────────────────────────

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Platform-wide accessibility compliance summary (US12)")
    public ResponseEntity<ApiResponse<AccessibilitySummaryDTO>> getSummary() {
        return ResponseEntity.ok(ApiResponse.success(accessibilityService.getSummary()));
    }

    // ── US12 AC1: WCAG checks ─────────────────────────────────────────────────

    @GetMapping("/wcag")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "List WCAG check results for all courses (US12 AC1)")
    public ResponseEntity<ApiResponse<List<WcagCheckResultDTO>>> getAllChecks() {
        return ResponseEntity.ok(ApiResponse.success(accessibilityService.getAllWcagChecks()));
    }

    @GetMapping("/wcag/non-compliant")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "List courses that are NOT WCAG AA compliant (US12 AC1)")
    public ResponseEntity<ApiResponse<List<WcagCheckResultDTO>>> getNonCompliant() {
        return ResponseEntity.ok(ApiResponse.success(accessibilityService.getNonCompliantCourses()));
    }

    @GetMapping("/wcag/course/{courseId}")
    @Operation(summary = "Get WCAG check result for a specific course (US12 AC1)")
    public ResponseEntity<ApiResponse<WcagCheckResultDTO>> getCourseCheck(
            @PathVariable Long courseId) {
        return ResponseEntity.ok(ApiResponse.success(accessibilityService.getWcagCheck(courseId)));
    }

    @PostMapping("/wcag/course/{courseId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(
        summary = "Submit / update WCAG check results for a course (US12 AC1)",
        description = "Curator / Accessibility Auditor records pass/fail for each WCAG 2.1 criterion. " +
                      "System auto-calculates overall compliance level and AA status."
    )
    public ResponseEntity<ApiResponse<WcagCheckResultDTO>> runCheck(
            @PathVariable Long courseId,
            @RequestBody RunWcagCheckRequest req) {
        return ResponseEntity.ok(ApiResponse.success(
                "WCAG check saved", accessibilityService.runWcagCheck(courseId, req)));
    }

    // ── US12 AC2: Alternative formats ─────────────────────────────────────────

    @GetMapping("/formats/course/{courseId}")
    @Operation(summary = "Get alternative formats for a course — learner-facing (US12 AC2)")
    public ResponseEntity<ApiResponse<List<AlternativeFormatDTO>>> getFormats(
            @PathVariable Long courseId) {
        return ResponseEntity.ok(ApiResponse.success(
                accessibilityService.getFormatsForCourse(courseId)));
    }

    @GetMapping("/formats/course/{courseId}/all")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Get all formats (including inactive) for a course — admin view (US12 AC2)")
    public ResponseEntity<ApiResponse<List<AlternativeFormatDTO>>> getAllFormats(
            @PathVariable Long courseId) {
        return ResponseEntity.ok(ApiResponse.success(
                accessibilityService.getAllFormats(courseId)));
    }

    @PostMapping("/formats/course/{courseId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(
        summary = "Add an alternative format to a course (US12 AC2)",
        description = "Upload a transcript, closed-caption file (SRT/VTT), audio description URL, " +
                      "screen-reader-ready version, easy-read, or sign-language video link."
    )
    public ResponseEntity<ApiResponse<AlternativeFormatDTO>> addFormat(
            @PathVariable Long courseId,
            @RequestBody AddAlternativeFormatRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Format added",
                        accessibilityService.addFormat(courseId, req)));
    }

    @PutMapping("/formats/{formatId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Update an alternative format (US12 AC2)")
    public ResponseEntity<ApiResponse<AlternativeFormatDTO>> updateFormat(
            @PathVariable Long formatId,
            @RequestBody AddAlternativeFormatRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Format updated",
                accessibilityService.updateFormat(formatId, req)));
    }

    @DeleteMapping("/formats/{formatId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Deactivate an alternative format (US12 AC2)")
    public ResponseEntity<ApiResponse<Void>> deleteFormat(@PathVariable Long formatId) {
        accessibilityService.deleteFormat(formatId);
        return ResponseEntity.ok(ApiResponse.success("Format removed", null));
    }

    // ── US12 AC3: Accessibility support cases ─────────────────────────────────

    @PostMapping("/support")
    @Operation(
        summary = "Raise an accessibility support case (US12 AC3)",
        description = "Pre-routes to the accessibility queue with standardised issue categories " +
                      "(MISSING_CAPTIONS, SCREEN_READER_ISSUE, COLOUR_CONTRAST, KEYBOARD_NAVIGATION, etc.) " +
                      "and a 48-hour SLA."
    )
    public ResponseEntity<ApiResponse<SupportCaseDTO>> createAccessibilityCase(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody AccessibilityCaseRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Accessibility case raised",
                        accessibilityService.createAccessibilityCase(principal.getId(), req)));
    }
}

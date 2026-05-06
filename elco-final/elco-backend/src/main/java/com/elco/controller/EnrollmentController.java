package com.elco.controller;

import com.elco.common.ApiResponse;
import com.elco.common.PagedResponse;
import com.elco.dto.enrollment.CompleteEnrollmentRequest;
import com.elco.dto.enrollment.EnrollRequest;
import com.elco.dto.enrollment.EnrollmentDTO;
import com.elco.security.UserPrincipal;
import com.elco.service.EnrollmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/enrollments")
@RequiredArgsConstructor
@Tag(name = "Enrollments", description = "Enrollment management with seat tracking and waitlist (US02)")
@SecurityRequirement(name = "bearerAuth")
public class EnrollmentController {

    private final EnrollmentService enrollmentService;

    @PostMapping
    @Operation(summary = "Enroll in a session (US02)",
               description = "Enrolls user in session. Adds to waitlist if full.")
    public ResponseEntity<ApiResponse<EnrollmentDTO>> enroll(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody EnrollRequest req) {

        Long userId = req.getUserId() != null ? req.getUserId() : principal.getId();
        EnrollmentDTO enrollment = enrollmentService.enroll(userId, req);
        String msg = "WAITLISTED".equals(enrollment.getStatus() != null
                ? enrollment.getStatus().name() : "")
                ? "Added to waitlist at position " + enrollment.getWaitlistPosition()
                : "Enrolled successfully";
        return ResponseEntity.ok(ApiResponse.success(msg, enrollment));
    }

    @GetMapping("/my")
    @Operation(summary = "Get my enrollments")
    public ResponseEntity<ApiResponse<PagedResponse<EnrollmentDTO>>> getMyEnrollments(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                enrollmentService.getUserEnrollments(principal.getId(), page, size)));
    }

    @GetMapping("/user/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get enrollments for a specific user (Admin only)")
    public ResponseEntity<ApiResponse<PagedResponse<EnrollmentDTO>>> getUserEnrollments(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                enrollmentService.getUserEnrollments(userId, page, size)));
    }

    @GetMapping("/session/{sessionId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Get enrollments for a session")
    public ResponseEntity<ApiResponse<PagedResponse<EnrollmentDTO>>> getSessionEnrollments(
            @PathVariable Long sessionId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                enrollmentService.getSessionEnrollments(sessionId, page, size)));
    }

    @GetMapping("/my/active")
    @Operation(summary = "Get my active enrollments")
    public ResponseEntity<ApiResponse<List<EnrollmentDTO>>> getMyActive(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success(
                enrollmentService.getUserActiveEnrollments(principal.getId())));
    }

    @PutMapping("/{id}/complete")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Mark enrollment as completed")
    public ResponseEntity<ApiResponse<EnrollmentDTO>> complete(
            @PathVariable Long id,
            @Valid @RequestBody CompleteEnrollmentRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Enrollment completed",
                enrollmentService.completeEnrollment(id, req)));
    }

    @PutMapping("/{id}/cancel")
    @Operation(summary = "Cancel my enrollment")
    public ResponseEntity<ApiResponse<EnrollmentDTO>> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success("Enrollment cancelled",
                enrollmentService.cancelEnrollment(id, principal.getId())));
    }
}

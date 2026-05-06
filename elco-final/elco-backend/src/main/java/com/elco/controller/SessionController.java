package com.elco.controller;

import com.elco.common.ApiResponse;
import com.elco.common.PagedResponse;
import com.elco.dto.session.*;
import com.elco.entity.SessionSurvey;
import com.elco.service.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
@Tag(name = "Sessions", description = "Instructor-led session management (US08)")
@SecurityRequirement(name = "bearerAuth")
public class SessionController {

    private final SessionService sessionService;

    // ── Basic session queries ─────────────────────────────────────────────

    @GetMapping("/upcoming")
    @Operation(summary = "Get all upcoming sessions")
    public ResponseEntity<ApiResponse<List<SessionDTO>>> getUpcoming() {
        return ResponseEntity.ok(ApiResponse.success(sessionService.getAllUpcomingSessions()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get session by ID")
    public ResponseEntity<ApiResponse<SessionDTO>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(sessionService.getSessionById(id)));
    }

    @GetMapping("/course/{courseId}")
    @Operation(summary = "Get sessions by course")
    public ResponseEntity<ApiResponse<PagedResponse<SessionDTO>>> getByCourse(
            @PathVariable Long courseId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.success(sessionService.getSessionsByCourse(courseId, page, size)));
    }

    @GetMapping("/course/{courseId}/upcoming")
    @Operation(summary = "Get upcoming sessions for a course")
    public ResponseEntity<ApiResponse<List<SessionDTO>>> getUpcomingByCourse(@PathVariable Long courseId) {
        return ResponseEntity.ok(ApiResponse.success(sessionService.getUpcomingSessions(courseId)));
    }

    @GetMapping("/instructor/{instructorId}")
    @Operation(summary = "Get sessions by instructor")
    public ResponseEntity<ApiResponse<PagedResponse<SessionDTO>>> getByInstructor(
            @PathVariable Long instructorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                sessionService.getInstructorSessions(instructorId, page, size)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Create a new session (US08) — optionally from a template")
    public ResponseEntity<ApiResponse<SessionDTO>> create(@Valid @RequestBody CreateSessionRequest req) {
        SessionDTO session = sessionService.createSession(req);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Session created", session));
    }

    @PutMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Cancel a session")
    public ResponseEntity<ApiResponse<SessionDTO>> cancel(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Session cancelled", sessionService.cancelSession(id)));
    }

    @PutMapping("/{id}/complete")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Mark session as completed — triggers survey dispatch (US08 AC3)")
    public ResponseEntity<ApiResponse<SessionDTO>> complete(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Session completed", sessionService.completeSession(id)));
    }

    // ── US08 AC1: Session Templates ───────────────────────────────────────

    @GetMapping("/templates")
    @Operation(summary = "List all active session templates (US08 AC1)")
    public ResponseEntity<ApiResponse<List<SessionTemplateDTO>>> listTemplates() {
        return ResponseEntity.ok(ApiResponse.success(sessionService.getAllTemplates()));
    }

    @GetMapping("/templates/{id}")
    @Operation(summary = "Get a session template by ID")
    public ResponseEntity<ApiResponse<SessionTemplateDTO>> getTemplate(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(sessionService.getTemplate(id)));
    }

    @PostMapping("/templates")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Create a new reusable session template (US08 AC1)")
    public ResponseEntity<ApiResponse<SessionTemplateDTO>> createTemplate(
            @RequestBody CreateSessionTemplateRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Template created", sessionService.createTemplate(req)));
    }

    @PutMapping("/templates/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Update a session template")
    public ResponseEntity<ApiResponse<SessionTemplateDTO>> updateTemplate(
            @PathVariable Long id, @RequestBody CreateSessionTemplateRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Template updated", sessionService.updateTemplate(id, req)));
    }

    @DeleteMapping("/templates/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Soft-delete (deactivate) a session template")
    public ResponseEntity<ApiResponse<Void>> deleteTemplate(@PathVariable Long id) {
        sessionService.deleteTemplate(id);
        return ResponseEntity.ok(ApiResponse.success("Template deactivated", null));
    }

    // ── US08 AC2: QR / One-Time Attendance Codes ─────────────────────────

    @PostMapping("/{id}/attendance-code")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Generate a one-time QR/code for attendance capture (US08 AC2)")
    public ResponseEntity<ApiResponse<SessionDTO>> generateAttendanceCode(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Attendance code generated",
                sessionService.generateAttendanceCode(id)));
    }

    @PostMapping("/{id}/check-in")
    @Operation(summary = "Learner self-check-in using attendance code (US08 AC2)")
    public ResponseEntity<ApiResponse<AttendanceDTO>> checkIn(
            @PathVariable Long id,
            @RequestParam Long userId,
            @RequestParam String code) {
        return ResponseEntity.ok(ApiResponse.success("Checked in successfully",
                sessionService.checkInWithCode(id, userId, code)));
    }

    @PutMapping("/{id}/attendance")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Instructor marks attendance (PRESENT/LATE/NO_SHOW) (US08 AC2)")
    public ResponseEntity<ApiResponse<AttendanceDTO>> markAttendance(
            @PathVariable Long id,
            @RequestBody MarkAttendanceRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Attendance recorded",
                sessionService.markAttendance(id, req)));
    }

    @GetMapping("/{id}/attendance")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Get attendance records for a session (US08 AC2)")
    public ResponseEntity<ApiResponse<List<AttendanceDTO>>> getAttendance(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(sessionService.getAttendance(id)));
    }

    // ── US08 AC3: Post-Session Surveys ────────────────────────────────────

    @PostMapping("/{id}/send-survey")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Manually dispatch post-session surveys to attendees (US08 AC3)")
    public ResponseEntity<ApiResponse<Void>> sendSurveys(@PathVariable Long id) {
        sessionService.sendSurveysForSession(id);
        return ResponseEntity.ok(ApiResponse.success("Surveys dispatched", null));
    }

    @PostMapping("/survey/submit")
    @Operation(summary = "Learner submits post-session survey response (US08 AC3)")
    public ResponseEntity<ApiResponse<Void>> submitSurvey(@RequestBody SurveySubmitRequest req) {
        sessionService.submitSurvey(req);
        return ResponseEntity.ok(ApiResponse.success("Survey submitted — thank you!", null));
    }

    @GetMapping("/{id}/survey-results")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "View aggregated survey results for a session (US08 AC3)")
    public ResponseEntity<ApiResponse<SurveyResultDTO>> getSurveyResults(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(sessionService.getSurveyResults(id)));
    }
}

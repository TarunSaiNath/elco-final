package com.elco.controller;

import com.elco.common.ApiResponse;
import com.elco.common.PagedResponse;
import com.elco.dto.assessment.AssessmentDTOs.*;
import com.elco.security.UserPrincipal;
import com.elco.service.AssessmentService;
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
@RequestMapping("/api/assessments")
@RequiredArgsConstructor
@Tag(name = "Assessments", description = "US06 — Proctoring & assessment integrity")
@SecurityRequirement(name = "bearerAuth")
public class AssessmentController {

    private final AssessmentService assessmentService;

    // ── Summary ───────────────────────────────────────────────────────────────

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN','INSTRUCTOR')")
    @Operation(summary = "Assessment platform summary (US06)")
    public ResponseEntity<ApiResponse<AssessmentSummaryDTO>> getSummary() {
        return ResponseEntity.ok(ApiResponse.success(assessmentService.getSummary()));
    }

    // ── US06 AC1: Quiz Management ─────────────────────────────────────────────

    @GetMapping("/quizzes/course/{courseId}")
    @Operation(summary = "List quizzes for a course (US06 AC1)")
    public ResponseEntity<ApiResponse<List<QuizDTO>>> getQuizzesByCourse(@PathVariable Long courseId) {
        return ResponseEntity.ok(ApiResponse.success(assessmentService.getQuizzesForCourse(courseId)));
    }

    @GetMapping("/quizzes/{quizId}")
    @Operation(summary = "Get quiz by ID (US06 AC1)")
    public ResponseEntity<ApiResponse<QuizDTO>> getQuiz(@PathVariable Long quizId) {
        return ResponseEntity.ok(ApiResponse.success(assessmentService.getQuiz(quizId)));
    }

    @PostMapping("/quizzes")
    @PreAuthorize("hasAnyRole('ADMIN','INSTRUCTOR')")
    @Operation(summary = "Create quiz with time limit, randomised bank, proctoring flag (US06 AC1)")
    public ResponseEntity<ApiResponse<QuizDTO>> createQuiz(@RequestBody CreateQuizRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Quiz created", assessmentService.createQuiz(req)));
    }

    @PutMapping("/quizzes/{quizId}")
    @PreAuthorize("hasAnyRole('ADMIN','INSTRUCTOR')")
    @Operation(summary = "Update a quiz (US06 AC1)")
    public ResponseEntity<ApiResponse<QuizDTO>> updateQuiz(
            @PathVariable Long quizId, @RequestBody CreateQuizRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Quiz updated", assessmentService.updateQuiz(quizId, req)));
    }

    @DeleteMapping("/quizzes/{quizId}")
    @PreAuthorize("hasAnyRole('ADMIN','INSTRUCTOR')")
    @Operation(summary = "Deactivate a quiz (US06 AC1)")
    public ResponseEntity<ApiResponse<Void>> deleteQuiz(@PathVariable Long quizId) {
        assessmentService.deleteQuiz(quizId);
        return ResponseEntity.ok(ApiResponse.success("Quiz deactivated", null));
    }

    // ── US06 AC1: Question Bank ───────────────────────────────────────────────

    @GetMapping("/quizzes/{quizId}/questions")
    @PreAuthorize("hasAnyRole('ADMIN','INSTRUCTOR')")
    @Operation(summary = "Get all questions in a quiz's bank (US06 AC1)")
    public ResponseEntity<ApiResponse<List<QuestionDTO>>> getQuestions(@PathVariable Long quizId) {
        return ResponseEntity.ok(ApiResponse.success(assessmentService.getQuestions(quizId)));
    }

    @PostMapping("/quizzes/{quizId}/questions")
    @PreAuthorize("hasAnyRole('ADMIN','INSTRUCTOR')")
    @Operation(summary = "Add a question to the bank (US06 AC1)")
    public ResponseEntity<ApiResponse<QuestionDTO>> addQuestion(
            @PathVariable Long quizId, @RequestBody CreateQuestionRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Question added", assessmentService.addQuestion(quizId, req)));
    }

    @DeleteMapping("/questions/{questionId}")
    @PreAuthorize("hasAnyRole('ADMIN','INSTRUCTOR')")
    @Operation(summary = "Remove a question from the bank (US06 AC1)")
    public ResponseEntity<ApiResponse<Void>> deleteQuestion(@PathVariable Long questionId) {
        assessmentService.deleteQuestion(questionId);
        return ResponseEntity.ok(ApiResponse.success("Question removed", null));
    }

    // ── US06 AC1+AC2: Attempt Lifecycle ──────────────────────────────────────

    @PostMapping("/quizzes/{quizId}/start")
    @Operation(summary = "Start a quiz attempt — draws random questions from bank (US06 AC1)")
    public ResponseEntity<ApiResponse<QuizAttemptDTO>> startAttempt(
            @PathVariable Long quizId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Attempt started",
                        assessmentService.startAttempt(quizId, principal.getId())));
    }

    @PostMapping("/quizzes/{quizId}/start-proctored")
    @Operation(summary = "Start proctored attempt — confirms identity first (US06 AC2)")
    public ResponseEntity<ApiResponse<QuizAttemptDTO>> startProctoredAttempt(
            @PathVariable Long quizId,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody IdentityConfirmRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Proctored attempt started",
                        assessmentService.startProctoredAttempt(quizId, principal.getId(), req)));
    }

    @PostMapping("/attempts/{attemptId}/submit")
    @Operation(summary = "Submit answers — auto-grades, locks result with SHA-256 hash (US06 AC1+AC3)")
    public ResponseEntity<ApiResponse<QuizAttemptDTO>> submitAttempt(
            @PathVariable Long attemptId,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody SubmitAttemptRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Attempt submitted",
                assessmentService.submitAttempt(attemptId, principal.getId(), req)));
    }

    @GetMapping("/attempts/{attemptId}")
    @Operation(summary = "Get attempt with hash verification (US06 AC3)")
    public ResponseEntity<ApiResponse<QuizAttemptDTO>> getAttempt(@PathVariable Long attemptId) {
        return ResponseEntity.ok(ApiResponse.success(assessmentService.getAttempt(attemptId)));
    }

    @GetMapping("/attempts/{attemptId}/verify")
    @PreAuthorize("hasAnyRole('ADMIN','INSTRUCTOR','COMPLIANCE')")
    @Operation(summary = "Verify result hash integrity — detects tampering (US06 AC3)")
    public ResponseEntity<ApiResponse<Boolean>> verifyIntegrity(@PathVariable Long attemptId) {
        boolean valid = assessmentService.verifyResultIntegrity(attemptId);
        return ResponseEntity.ok(ApiResponse.success(
                valid ? "Result integrity verified ✅" : "⚠️ Hash mismatch — possible tampering!", valid));
    }

    @GetMapping("/quizzes/{quizId}/attempts")
    @PreAuthorize("hasAnyRole('ADMIN','INSTRUCTOR')")
    @Operation(summary = "All attempts for a quiz — admin/instructor view (US06 AC3)")
    public ResponseEntity<ApiResponse<PagedResponse<QuizAttemptDTO>>> getAttemptsByQuiz(
            @PathVariable Long quizId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                PagedResponse.from(assessmentService.getAttemptsForQuiz(quizId, page, size))));
    }

    @GetMapping("/my-attempts")
    @Operation(summary = "Get my attempts (US06)")
    public ResponseEntity<ApiResponse<PagedResponse<QuizAttemptDTO>>> getMyAttempts(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                PagedResponse.from(assessmentService.getMyAttempts(principal.getId(), page, size))));
    }

    @PutMapping("/attempts/{attemptId}/invalidate")
    @PreAuthorize("hasAnyRole('ADMIN','COMPLIANCE')")
    @Operation(summary = "Invalidate a result — logged in tamper-evident audit trail (US06 AC3)")
    public ResponseEntity<ApiResponse<QuizAttemptDTO>> invalidateAttempt(
            @PathVariable Long attemptId,
            @RequestBody InvalidateAttemptRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Result invalidated",
                assessmentService.invalidateAttempt(attemptId, req)));
    }

    // ── US06 AC2: Proctoring Incidents ────────────────────────────────────────

    @PostMapping("/incidents")
    @Operation(summary = "Flag a proctoring / identity incident (US06 AC2)")
    public ResponseEntity<ApiResponse<ProctoringIncidentDTO>> flagIncident(
            @RequestBody FlagIncidentRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Incident flagged", assessmentService.flagIncident(req)));
    }

    @GetMapping("/incidents")
    @PreAuthorize("hasAnyRole('ADMIN','INSTRUCTOR','COMPLIANCE')")
    @Operation(summary = "List all open proctoring incidents (US06 AC2)")
    public ResponseEntity<ApiResponse<PagedResponse<ProctoringIncidentDTO>>> getOpenIncidents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                PagedResponse.from(assessmentService.getOpenIncidents(page, size))));
    }

    @GetMapping("/attempts/{attemptId}/incidents")
    @PreAuthorize("hasAnyRole('ADMIN','INSTRUCTOR','COMPLIANCE')")
    @Operation(summary = "Get incidents for a specific attempt (US06 AC2)")
    public ResponseEntity<ApiResponse<List<ProctoringIncidentDTO>>> getIncidentsForAttempt(
            @PathVariable Long attemptId) {
        return ResponseEntity.ok(ApiResponse.success(
                assessmentService.getIncidentsForAttempt(attemptId)));
    }

    @PutMapping("/incidents/{incidentId}/resolve")
    @PreAuthorize("hasAnyRole('ADMIN','INSTRUCTOR','COMPLIANCE')")
    @Operation(summary = "Resolve a proctoring incident (US06 AC2)")
    public ResponseEntity<ApiResponse<ProctoringIncidentDTO>> resolveIncident(
            @PathVariable Long incidentId,
            @RequestBody ResolveIncidentRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Incident resolved",
                assessmentService.resolveIncident(incidentId, req)));
    }
}

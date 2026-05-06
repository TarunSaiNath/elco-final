package com.elco.controller;

import com.elco.common.ApiResponse;
import com.elco.common.PagedResponse;
import com.elco.dto.course.*;
import com.elco.service.AuditService;
import com.elco.service.CourseService;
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

/**
 * US07 – Course management endpoints.
 *
 * Workflow:
 *   POST   /api/courses                    → create (DRAFT)
 *   PUT    /api/courses/{id}               → update (DRAFT only)
 *   POST   /api/courses/{id}/submit-review → curator submits for review
 *   POST   /api/courses/{id}/review        → admin/curator approves or rejects
 *   PUT    /api/courses/{id}/publish       → admin direct-publish (bypass review)
 *   PUT    /api/courses/{id}/archive       → admin manual archive
 *
 * Version history:
 *   GET    /api/courses/{id}/versions           → full version list
 *   GET    /api/courses/{id}/versions/{vNum}    → single version
 *   POST   /api/courses/{id}/rollback/{vNum}    → rollback to version
 *
 * Admin views:
 *   GET    /api/courses/admin/all            → all courses any status
 *   GET    /api/courses/admin/under-review   → reviewer inbox
 */
@RestController
@RequestMapping("/api/courses")
@RequiredArgsConstructor
@Tag(name = "Courses", description = "Course lifecycle management (US07)")
@SecurityRequirement(name = "bearerAuth")
public class CourseController {

    private final CourseService courseService;
    private final AuditService  auditService;

    // ── Discovery (unchanged) ─────────────────────────────────────────────

    @GetMapping("/search")
    @Operation(summary = "Search published courses")
    public ResponseEntity<ApiResponse<PagedResponse<CourseDTO>>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0")     int page,
            @RequestParam(defaultValue = "20")    int size,
            @RequestParam(defaultValue = "title") String sortBy,
            @RequestParam(defaultValue = "asc")   String sortDir) {

        CourseSearchRequest req = new CourseSearchRequest();
        req.setKeyword(keyword); req.setCategory(category);
        req.setPage(page); req.setSize(size);
        req.setSortBy(sortBy); req.setSortDir(sortDir);
        return ResponseEntity.ok(ApiResponse.success(courseService.searchCourses(req)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get course by ID (includes version number)")
    public ResponseEntity<ApiResponse<CourseDTO>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(courseService.getCourseById(id)));
    }

    @GetMapping("/categories")
    @Operation(summary = "Get all published course categories")
    public ResponseEntity<ApiResponse<List<String>>> getCategories() {
        return ResponseEntity.ok(ApiResponse.success(courseService.getCategories()));
    }

    @GetMapping("/mandatory")
    @Operation(summary = "Get mandatory courses")
    public ResponseEntity<ApiResponse<List<CourseDTO>>> getMandatory() {
        return ResponseEntity.ok(ApiResponse.success(courseService.getMandatoryCourses()));
    }

    // ── Admin views ───────────────────────────────────────────────────────

    @GetMapping("/admin/all")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "All courses regardless of status — admin view (US07)")
    public ResponseEntity<ApiResponse<List<CourseDTO>>> getAllAdmin() {
        return ResponseEntity.ok(ApiResponse.success(courseService.getAllCoursesAdmin()));
    }

    @GetMapping("/admin/under-review")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Reviewer inbox — courses waiting for approval (US07)")
    public ResponseEntity<ApiResponse<List<CourseDTO>>> getUnderReview() {
        return ResponseEntity.ok(ApiResponse.success(courseService.getCoursesUnderReview()));
    }

    // ── Create / Update ───────────────────────────────────────────────────

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Create course in DRAFT status (US07)")
    public ResponseEntity<ApiResponse<CourseDTO>> create(
            @Valid @RequestBody CreateCourseRequest req) {
        CourseDTO course = courseService.createCourse(req);
        auditService.log("CREATE_COURSE", "Course", String.valueOf(course.getId()),
            "Created: " + course.getTitle());
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success("Course created as DRAFT", course));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Update a DRAFT course — locked during UNDER_REVIEW (US07)")
    public ResponseEntity<ApiResponse<CourseDTO>> update(
            @PathVariable Long id, @Valid @RequestBody CreateCourseRequest req) {
        CourseDTO course = courseService.updateCourse(id, req);
        auditService.log("UPDATE_COURSE", "Course", String.valueOf(id),
            "Updated course " + id + (req.getChangeNote() != null ? ": " + req.getChangeNote() : ""));
        return ResponseEntity.ok(ApiResponse.success("Course updated", course));
    }

    // ── US07: Review workflow ─────────────────────────────────────────────

    @PostMapping("/{id}/submit-review")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(
        summary = "Submit course for review — DRAFT → UNDER_REVIEW (US07)",
        description = "Curator submits a DRAFT course for admin/reviewer approval. " +
                      "Course is locked for editing until approved or rejected."
    )
    public ResponseEntity<ApiResponse<CourseDTO>> submitForReview(@PathVariable Long id) {
        CourseDTO course = courseService.submitForReview(id);
        auditService.log("SUBMIT_FOR_REVIEW", "Course", String.valueOf(id),
            "Course " + id + " submitted for review");
        return ResponseEntity.ok(ApiResponse.success(
            "Course submitted for review. An admin will approve or reject it.", course));
    }

    @PostMapping("/{id}/review")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Approve or reject a course under review (US07)",
        description = """
            Reviewer approves or rejects a course in UNDER_REVIEW state.

            approved=true  → status becomes PUBLISHED
            approved=false → status returns to DRAFT, reviewNotes shown to curator

            Acceptance criterion: "Draft → Review → Publish workflow with role-based approvals"
            """
    )
    public ResponseEntity<ApiResponse<CourseDTO>> review(
            @PathVariable Long id,
            @RequestBody ReviewCourseRequest req) {
        CourseDTO course = courseService.reviewCourse(id, req);
        String action = req.isApproved() ? "APPROVE_COURSE" : "REJECT_COURSE";
        auditService.log(action, "Course", String.valueOf(id),
            (req.isApproved() ? "Approved" : "Rejected") + " course " + id +
            (req.getReviewNotes() != null ? ": " + req.getReviewNotes() : ""));
        String msg = req.isApproved()
            ? "Course approved and published!"
            : "Course rejected and returned to DRAFT. Curator notified.";
        return ResponseEntity.ok(ApiResponse.success(msg, course));
    }

    @PutMapping("/{id}/publish")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin direct-publish — bypasses review queue (US07)")
    public ResponseEntity<ApiResponse<CourseDTO>> publish(@PathVariable Long id) {
        CourseDTO course = courseService.publishCourse(id);
        auditService.log("PUBLISH_COURSE", "Course", String.valueOf(id),
            "Published course " + id + " (admin override)");
        return ResponseEntity.ok(ApiResponse.success("Course published", course));
    }

    @PutMapping("/{id}/archive")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Archive a course manually (US07)")
    public ResponseEntity<ApiResponse<CourseDTO>> archive(@PathVariable Long id) {
        CourseDTO course = courseService.archiveCourse(id);
        auditService.log("ARCHIVE_COURSE", "Course", String.valueOf(id),
            "Archived course " + id);
        return ResponseEntity.ok(ApiResponse.success("Course archived", course));
    }

    // ── US07: Version history & rollback ─────────────────────────────────

    @GetMapping("/{id}/versions")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(
        summary = "Get full version history of a course (US07)",
        description = "Returns all snapshots newest-first. Each entry includes the diff vs the previous version."
    )
    public ResponseEntity<ApiResponse<List<CourseVersionDTO>>> getVersionHistory(
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(courseService.getVersionHistory(id)));
    }

    @GetMapping("/{id}/versions/{versionNumber}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
    @Operation(summary = "Get a specific historical version (US07)")
    public ResponseEntity<ApiResponse<CourseVersionDTO>> getVersion(
            @PathVariable Long id, @PathVariable int versionNumber) {
        return ResponseEntity.ok(ApiResponse.success(courseService.getVersion(id, versionNumber)));
    }

    @PostMapping("/{id}/rollback/{versionNumber}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Rollback course to a previous version (US07)",
        description = """
            Restores title, description, category, duration, contentUrl from the chosen snapshot.
            The rollback itself is saved as a new version so it is auditable.
            Status is reset to DRAFT so the rolled-back content goes through review again.

            Acceptance criterion: "Version history with diffs and rollback"
            """
    )
    public ResponseEntity<ApiResponse<CourseDTO>> rollback(
            @PathVariable Long id, @PathVariable int versionNumber) {
        CourseDTO course = courseService.rollback(id, versionNumber);
        auditService.log("ROLLBACK_COURSE", "Course", String.valueOf(id),
            "Rolled back to version " + versionNumber);
        return ResponseEntity.ok(ApiResponse.success(
            "Course rolled back to version " + versionNumber + " and returned to DRAFT.", course));
    }
}

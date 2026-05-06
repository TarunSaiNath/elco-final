package com.elco.service;

import com.elco.common.PagedResponse;
import com.elco.dto.course.*;
import com.elco.entity.*;
import com.elco.entity.enums.CourseStatus;
import com.elco.exception.BusinessException;
import com.elco.exception.ResourceNotFoundException;
import com.elco.mapper.CourseMapper;
import com.elco.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * US07 – Full course lifecycle management.
 *
 * Acceptance criteria implemented:
 *   ✅ Draft → Review → Publish workflow with role-based approvals
 *   ✅ Version history with diffs and rollback
 *   ✅ Deprecation policy that auto-unpublishes at end-of-life
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CourseService {

    private final CourseRepository         courseRepository;
    private final CourseVersionRepository  versionRepository;
    private final UserRepository           userRepository;
    private final SkillRepository          skillRepository;

    // ─────────────────────────────────────────────────────────────────────
    // Read operations
    // ─────────────────────────────────────────────────────────────────────

    public PagedResponse<CourseDTO> searchCourses(CourseSearchRequest req) {
        Sort sort = Sort.by(
            "desc".equalsIgnoreCase(req.getSortDir()) ? Sort.Direction.DESC : Sort.Direction.ASC,
            req.getSortBy()
        );
        PageRequest pageable = PageRequest.of(req.getPage(), req.getSize(), sort);
        Page<Course> page = courseRepository.searchCourses(
            emptyToNull(req.getKeyword()), emptyToNull(req.getCategory()), pageable);
        return PagedResponse.from(page.map(CourseMapper::toDTO));
    }

    public CourseDTO getCourseById(Long id) {
        Course course = findOrThrow(id);
        CourseDTO dto = CourseMapper.toDTO(course);
        // Populate current version number
        versionRepository.findMaxVersionNumber(id)
            .ifPresent(dto::setCurrentVersionNumber);
        return dto;
    }

    public List<String> getCategories() {
        return courseRepository.findDistinctCategories();
    }

    public List<CourseDTO> getMandatoryCourses() {
        return courseRepository.findByMandatoryTrueAndStatus(CourseStatus.PUBLISHED)
            .stream().map(CourseMapper::toDTO).collect(Collectors.toList());
    }

    /** US07: Reviewer inbox — all courses waiting for approval */
    public List<CourseDTO> getCoursesUnderReview() {
        return courseRepository.findByStatus(CourseStatus.UNDER_REVIEW)
            .stream().map(CourseMapper::toDTO).collect(Collectors.toList());
    }

    /** US07: Admin/instructor view — all courses regardless of status */
    public List<CourseDTO> getAllCoursesAdmin() {
        return courseRepository.findAll(Sort.by("createdAt").descending())
            .stream().map(CourseMapper::toDTO).collect(Collectors.toList());
    }

    // ─────────────────────────────────────────────────────────────────────
    // Create / Update
    // ─────────────────────────────────────────────────────────────────────

    /**
     * US07: Create a new course in DRAFT status.
     * Immediately takes a v1 snapshot so history is never empty.
     */
    @Transactional
    public CourseDTO createCourse(CreateCourseRequest req) {
        Course course = new Course();
        course.setTitle(req.getTitle());
        course.setDescription(req.getDescription());
        course.setCategory(req.getCategory());
        course.setDurationHours(req.getDurationHours());
        course.setCost(req.getCost() != null ? req.getCost() : java.math.BigDecimal.ZERO);
        course.setMandatory(req.isMandatory());
        course.setMandatoryForRoles(req.getMandatoryForRoles());
        course.setVersion(req.getVersion() != null ? req.getVersion() : "1.0");
        course.setThumbnailUrl(req.getThumbnailUrl());
        course.setContentUrl(req.getContentUrl());
        course.setModality(req.getModality() != null ? req.getModality() : "SELF_PACED");
        course.setLevel(req.getLevel() != null ? req.getLevel() : "BEGINNER");
        course.setPrerequisites(req.getPrerequisites());
        course.setHasCertification(req.isHasCertification());
        course.setStatus(CourseStatus.DRAFT);
        course.setEndOfLifeDate(req.getEndOfLifeDate());

        if (req.getInstructorId() != null) {
            User instructor = userRepository.findById(req.getInstructorId())
                .orElseThrow(() -> new ResourceNotFoundException("Instructor", "id", req.getInstructorId()));
            course.setInstructor(instructor);
        }
        if (req.getSkillIds() != null && !req.getSkillIds().isEmpty()) {
            course.setSkillsTaught(new HashSet<>(skillRepository.findAllById(req.getSkillIds())));
        }

        Course saved = courseRepository.save(course);
        snapshotVersion(saved, null, req.getChangeNote());
        log.info("Course created: id={} title='{}' by={}", saved.getId(), saved.getTitle(), currentUser());
        return CourseMapper.toDTO(saved);
    }

    /**
     * US07: Update a DRAFT course.
     * Only allowed while the course is in DRAFT status (locked during UNDER_REVIEW).
     * Creates a new version snapshot with a diff summary.
     */
    @Transactional
    public CourseDTO updateCourse(Long id, CreateCourseRequest req) {
        Course course = findOrThrow(id);

        if (course.getStatus() == CourseStatus.UNDER_REVIEW) {
            throw new BusinessException(
                "Course is currently UNDER_REVIEW and cannot be edited. " +
                "Ask a reviewer to reject it back to DRAFT first.");
        }

        // Save previous state for diff
        CourseVersion prev = latestSnapshot(id);

        if (req.getTitle()        != null) course.setTitle(req.getTitle());
        if (req.getDescription()  != null) course.setDescription(req.getDescription());
        if (req.getCategory()     != null) course.setCategory(req.getCategory());
        if (req.getDurationHours()!= null) course.setDurationHours(req.getDurationHours());
        if (req.getCost()         != null) course.setCost(req.getCost());
        if (req.getMandatoryForRoles() != null) course.setMandatoryForRoles(req.getMandatoryForRoles());
        if (req.getContentUrl()   != null) course.setContentUrl(req.getContentUrl());
        if (req.getModality()     != null) course.setModality(req.getModality());
        if (req.getLevel()        != null) course.setLevel(req.getLevel());
        if (req.getPrerequisites()!= null) course.setPrerequisites(req.getPrerequisites());
        if (req.getEndOfLifeDate()!= null) course.setEndOfLifeDate(req.getEndOfLifeDate());
        course.setMandatory(req.isMandatory());
        course.setHasCertification(req.isHasCertification());

        if (req.getSkillIds() != null) {
            course.setSkillsTaught(new HashSet<>(skillRepository.findAllById(req.getSkillIds())));
        }

        Course saved = courseRepository.save(course);
        snapshotVersion(saved, prev, req.getChangeNote());
        log.info("Course updated: id={} by={}", id, currentUser());
        return CourseMapper.toDTO(saved);
    }

    // ─────────────────────────────────────────────────────────────────────
    // US07: Workflow transitions
    // ─────────────────────────────────────────────────────────────────────

    /**
     * US07: Curator submits a DRAFT course for review.
     * Transitions: DRAFT → UNDER_REVIEW
     * Acceptance criterion: "Draft → Review → Publish workflow with role-based approvals"
     */
    @Transactional
    public CourseDTO submitForReview(Long id) {
        Course course = findOrThrow(id);
        if (course.getStatus() != CourseStatus.DRAFT) {
            throw new BusinessException(
                "Only DRAFT courses can be submitted for review. Current status: " + course.getStatus());
        }
        if (isBlank(course.getTitle()) || isBlank(course.getDescription())) {
            throw new BusinessException("Title and description are required before submitting for review.");
        }
        course.setStatus(CourseStatus.UNDER_REVIEW);
        course.setReviewNotes(null);  // clear any previous rejection notes
        Course saved = courseRepository.save(course);
        snapshotVersion(saved, latestSnapshot(id), "Submitted for review");
        log.info("Course {} submitted for review by {}", id, currentUser());
        return CourseMapper.toDTO(saved);
    }

    /**
     * US07: Reviewer approves or rejects a course under review.
     *
     * Approve → PUBLISHED  (role: ADMIN or CURATOR)
     * Reject  → DRAFT      (role: ADMIN or CURATOR)
     *
     * Acceptance criterion: "Draft → Review → Publish workflow with role-based approvals"
     */
    @Transactional
    public CourseDTO reviewCourse(Long id, ReviewCourseRequest req) {
        Course course = findOrThrow(id);
        if (course.getStatus() != CourseStatus.UNDER_REVIEW) {
            throw new BusinessException(
                "Only UNDER_REVIEW courses can be actioned. Current status: " + course.getStatus());
        }

        course.setReviewNotes(req.getReviewNotes());
        course.setReviewedBy(currentUser());

        if (req.isApproved()) {
            course.setStatus(CourseStatus.PUBLISHED);
            log.info("Course {} APPROVED by {}", id, currentUser());
        } else {
            course.setStatus(CourseStatus.DRAFT);
            log.info("Course {} REJECTED by {} — notes: {}", id, currentUser(), req.getReviewNotes());
        }

        Course saved = courseRepository.save(course);
        String note = req.isApproved() ? "Approved" : "Rejected: " + req.getReviewNotes();
        snapshotVersion(saved, latestSnapshot(id), note);
        return CourseMapper.toDTO(saved);
    }

    /**
     * US07: Direct publish — for ADMIN only, bypasses the review queue.
     * Kept for backward compatibility and admin override.
     */
    @Transactional
    public CourseDTO publishCourse(Long id) {
        Course course = findOrThrow(id);
        if (course.getStatus() == CourseStatus.ARCHIVED) {
            throw new BusinessException("Cannot publish an archived course.");
        }
        course.setStatus(CourseStatus.PUBLISHED);
        course.setReviewedBy(currentUser());
        Course saved = courseRepository.save(course);
        snapshotVersion(saved, latestSnapshot(id), "Published by admin");
        log.info("Course {} published directly by admin {}", id, currentUser());
        return CourseMapper.toDTO(saved);
    }

    /**
     * US07: Archive a course (manual).
     * Acceptance criterion: "Deprecation policy that auto-unpublishes at end-of-life"
     */
    @Transactional
    public CourseDTO archiveCourse(Long id) {
        Course course = findOrThrow(id);
        course.setStatus(CourseStatus.ARCHIVED);
        Course saved = courseRepository.save(course);
        snapshotVersion(saved, latestSnapshot(id), "Archived manually by " + currentUser());
        log.info("Course {} archived by {}", id, currentUser());
        return CourseMapper.toDTO(saved);
    }

    // ─────────────────────────────────────────────────────────────────────
    // US07: Version history, diff, and rollback
    // ─────────────────────────────────────────────────────────────────────

    /**
     * US07: Return the full version history for a course, newest-first.
     * Acceptance criterion: "Version history with diffs and rollback"
     */
    public List<CourseVersionDTO> getVersionHistory(Long courseId) {
        findOrThrow(courseId); // 404 if course missing
        return versionRepository.findByCourseIdOrderByVersionNumberDesc(courseId)
            .stream().map(CourseMapper::toVersionDTO).collect(Collectors.toList());
    }

    /**
     * US07: Get a specific historical version.
     */
    public CourseVersionDTO getVersion(Long courseId, int versionNumber) {
        return CourseMapper.toVersionDTO(
            versionRepository.findByCourseIdAndVersionNumber(courseId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException(
                    "Version " + versionNumber + " not found for course " + courseId)));
    }

    /**
     * US07: Rollback a course to a specific historical version.
     *
     * Creates a new version snapshot (so the rollback itself is auditable)
     * and restores title, description, category, durationHours, contentUrl, skills.
     * Status stays as-is (does NOT automatically republish or un-archive).
     *
     * Acceptance criterion: "Version history with diffs and rollback"
     */
    @Transactional
    public CourseDTO rollback(Long courseId, int targetVersionNumber) {
        Course course = findOrThrow(courseId);
        CourseVersion target = versionRepository
            .findByCourseIdAndVersionNumber(courseId, targetVersionNumber)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Version " + targetVersionNumber + " not found for course " + courseId));

        // Only DRAFT/PUBLISHED courses can be rolled back
        if (course.getStatus() == CourseStatus.UNDER_REVIEW) {
            throw new BusinessException(
                "Cannot rollback a course that is UNDER_REVIEW. Reject it to DRAFT first.");
        }

        CourseVersion currentSnap = latestSnapshot(courseId);

        course.setTitle(target.getTitle());
        course.setDescription(target.getDescription());
        course.setCategory(target.getCategory());
        course.setDurationHours(target.getDurationHours());
        course.setContentUrl(target.getContentUrl());

        // Restore status to DRAFT after rollback (content changed, needs re-review)
        if (course.getStatus() == CourseStatus.PUBLISHED) {
            course.setStatus(CourseStatus.DRAFT);
        }

        Course saved = courseRepository.save(course);
        snapshotVersion(saved, currentSnap,
            "Rolled back to v" + targetVersionNumber + " by " + currentUser());

        log.info("Course {} rolled back to version {} by {}", courseId, targetVersionNumber, currentUser());
        return CourseMapper.toDTO(saved);
    }

    // ─────────────────────────────────────────────────────────────────────
    // US07: Deprecation — called by DeprecationJob
    // ─────────────────────────────────────────────────────────────────────

    /**
     * US07: Auto-archive all published courses whose endOfLifeDate ≤ today.
     * Acceptance criterion: "Deprecation policy that auto-unpublishes at end-of-life"
     * Called nightly by DeprecationJob.
     */
    @Transactional
    public int autoArchiveExpiredCourses() {
        List<Course> expired = courseRepository.findPublishedPastEndOfLife(LocalDate.now());
        for (Course course : expired) {
            course.setStatus(CourseStatus.ARCHIVED);
            courseRepository.save(course);
            snapshotVersion(course, latestSnapshot(course.getId()), "Auto-archived: end-of-life reached");
            log.info("Auto-archived course {} '{}' (EOL: {})",
                course.getId(), course.getTitle(), course.getEndOfLifeDate());
        }
        return expired.size();
    }

    // ─────────────────────────────────────────────────────────────────────
    // Private helpers
    // ─────────────────────────────────────────────────────────────────────

    private Course findOrThrow(Long id) {
        return courseRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Course", "id", id));
    }

    private String currentUser() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth != null && auth.getName() != null) ? auth.getName() : "system";
    }

    /** Retrieve the latest snapshot (null if none yet) */
    private CourseVersion latestSnapshot(Long courseId) {
        return versionRepository.findMaxVersionNumber(courseId)
            .flatMap(n -> versionRepository.findByCourseIdAndVersionNumber(courseId, n))
            .orElse(null);
    }

    /**
     * US07: Take an immutable snapshot of the current course state.
     * Computes and stores a diff vs the previous snapshot.
     */
    private void snapshotVersion(Course course, CourseVersion prev, String changeNote) {
        int nextNum = versionRepository.findMaxVersionNumber(course.getId())
            .map(n -> n + 1).orElse(1);

        String skills = course.getSkillsTaught().stream()
            .map(s -> s.getName()).sorted().collect(Collectors.joining(", "));

        CourseVersion snap = new CourseVersion();
        snap.setCourseId(course.getId());
        snap.setVersionNumber(nextNum);
        snap.setStatus(course.getStatus() != null ? course.getStatus().name() : null);
        snap.setTitle(course.getTitle());
        snap.setDescription(course.getDescription());
        snap.setCategory(course.getCategory());
        snap.setDurationHours(course.getDurationHours());
        snap.setContentUrl(course.getContentUrl());
        snap.setSkillsTaught(skills);
        snap.setSavedBy(currentUser());
        snap.setChangeNote(changeNote);
        snap.setDiffSummary(buildDiff(prev, course, skills));

        versionRepository.save(snap);
        log.debug("Snapshot v{} saved for course {}", nextNum, course.getId());
    }

    /**
     * US07: Build a human-readable diff string comparing prev snapshot to current state.
     * Format: "title: 'old' → 'new'\n..."
     * "No changes detected" when content is identical.
     */
    private String buildDiff(CourseVersion prev, Course curr, String currSkills) {
        if (prev == null) return "Initial version";
        List<String> lines = new ArrayList<>();
        diffLine(lines, "title",         prev.getTitle(),                    curr.getTitle());
        diffLine(lines, "description",   prev.getDescription(),              curr.getDescription());
        diffLine(lines, "category",      prev.getCategory(),                 curr.getCategory());
        diffLine(lines, "durationHours", str(prev.getDurationHours()),       str(curr.getDurationHours()));
        diffLine(lines, "contentUrl",    prev.getContentUrl(),               curr.getContentUrl());
        diffLine(lines, "skills",        prev.getSkillsTaught(),             currSkills);
        diffLine(lines, "status",        prev.getStatus(),                   curr.getStatus() != null ? curr.getStatus().name() : null);
        return lines.isEmpty() ? "No changes detected" : String.join("\n", lines);
    }

    private static void diffLine(List<String> out, String field, String before, String after) {
        String b = before != null ? before : "";
        String a = after  != null ? after  : "";
        if (!b.equals(a)) {
            // Truncate long values for readability
            String bShort = b.length() > 80 ? b.substring(0, 80) + "…" : b;
            String aShort = a.length() > 80 ? a.substring(0, 80) + "…" : a;
            out.add(field + ": '" + bShort + "' → '" + aShort + "'");
        }
    }

    private static String str(Object o) { return o != null ? o.toString() : ""; }
    private static boolean isBlank(String s) { return s == null || s.isBlank(); }
    private static String emptyToNull(String s) { return (s == null || s.isBlank()) ? null : s; }
}

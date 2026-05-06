package com.elco.service;

import com.elco.common.PagedResponse;
import com.elco.dto.learningpath.CreateLearningPathRequest;
import com.elco.dto.learningpath.LearningPathDTO;
import com.elco.dto.skill.SkillDTO;
import com.elco.entity.*;
import com.elco.entity.enums.EnrollmentStatus;
import com.elco.exception.BusinessException;
import com.elco.exception.ResourceNotFoundException;
import com.elco.mapper.LearningPathMapper;
import com.elco.repository.CourseRepository;
import com.elco.repository.EnrollmentRepository;
import com.elco.repository.LearningPathRepository;
import com.elco.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class LearningPathService {

    private final LearningPathRepository learningPathRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final SkillService skillService;

    // ─────────────────────────────────────────────────────────────────────
    // Read operations
    // ─────────────────────────────────────────────────────────────────────

    public PagedResponse<LearningPathDTO> getAllActive(int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("name").ascending());
        Page<LearningPath> paths = learningPathRepository.findByActiveTrue(pageable);
        // No user context → no completion data
        return PagedResponse.from(paths.map(lp -> LearningPathMapper.toDTO(lp)));
    }

    public LearningPathDTO getById(Long id) {
        return LearningPathMapper.toDTO(learningPathRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("LearningPath", "id", id)));
    }

    public List<LearningPathDTO> getByRole(String targetRole) {
        return learningPathRepository.findByActiveTrueAndTargetRole(targetRole)
                .stream().map(LearningPathMapper::toDTO).collect(Collectors.toList());
    }

    /**
     * US03: Recommended paths enriched with per-user completion data.
     * Skill-gap logic unchanged; completion percentage is now populated.
     */
    @Transactional(readOnly = true)
    public List<LearningPathDTO> getRecommendedForUser(Long userId) {
        var gap = skillService.getSkillGap(userId);
        Set<Long> gapSkillIds = new HashSet<>();
        gap.getMissingSkills().stream().map(SkillDTO::getId).forEach(gapSkillIds::add);
        gap.getPartialSkills().stream().map(SkillDTO::getId).forEach(gapSkillIds::add);

        List<LearningPath> candidates = learningPathRepository
                .findByActiveTrueAndTargetRole(gap.getJobTitle());
        if (candidates.isEmpty()) {
            candidates = learningPathRepository.findByActiveTrue();
        }

        List<LearningPath> filtered = gapSkillIds.isEmpty() ? candidates :
            candidates.stream()
                .filter(path -> path.getItems().stream()
                        .map(LearningPathItem::getCourse)
                        .flatMap(course -> course.getSkillsTaught().stream())
                        .anyMatch(skill -> gapSkillIds.contains(skill.getId())))
                .collect(Collectors.toList());

        // US03: attach per-user completion info
        return filtered.stream()
                .map(lp -> enrichWithCompletion(lp, userId))
                .collect(Collectors.toList());
    }

    /**
     * US03: All active paths enriched with per-user completion data
     * so the learner-facing page can render accurate progress bars.
     */
    @Transactional(readOnly = true)
    public List<LearningPathDTO> getAllActiveForUser(Long userId) {
        return learningPathRepository.findByActiveTrue().stream()
                .map(lp -> enrichWithCompletion(lp, userId))
                .collect(Collectors.toList());
    }

    // ─────────────────────────────────────────────────────────────────────
    // Mutating operations
    // ─────────────────────────────────────────────────────────────────────

    @Transactional
    public LearningPathDTO create(Long creatorId, CreateLearningPathRequest req) {
        User creator = userRepository.findById(creatorId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", creatorId));

        LearningPath lp = new LearningPath();
        lp.setName(req.getName());
        lp.setDescription(req.getDescription());
        lp.setTargetRole(req.getTargetRole());
        lp.setEstimatedHours(req.getEstimatedHours());
        lp.setCreatedByUser(creator);
        lp.setActive(true);
        // US03: new fields
        lp.setApprovalStatus("DRAFT");
        lp.setPathVersion(1);
        if (req.getDeadline() != null) lp.setDeadline(req.getDeadline());

        if (req.getCourseIds() != null && !req.getCourseIds().isEmpty()) {
            List<Course> courses = courseRepository.findAllById(req.getCourseIds());
            for (int i = 0; i < courses.size(); i++) {
                LearningPathItem item = new LearningPathItem();
                item.setLearningPath(lp);
                item.setCourse(courses.get(i));
                item.setOrderIndex(i + 1);
                item.setMandatory(true);
                lp.getItems().add(item);
            }
        }

        return LearningPathMapper.toDTO(learningPathRepository.save(lp));
    }

    /**
     * US03: Manager submits a learning path for approval.
     * Increments pathVersion and transitions to PENDING_REVIEW.
     */
    @Transactional
    public LearningPathDTO submitForApproval(Long pathId, Long requestingUserId) {
        LearningPath lp = getLpOrThrow(pathId);
        if ("PENDING_REVIEW".equals(lp.getApprovalStatus())
                || "APPROVED".equals(lp.getApprovalStatus())) {
            throw new BusinessException("Learning path is already submitted or approved");
        }
        lp.setApprovalStatus("PENDING_REVIEW");
        log.info("Learning path {} submitted for approval by user {}", pathId, requestingUserId);
        return LearningPathMapper.toDTO(learningPathRepository.save(lp));
    }

    /**
     * US03: Admin/manager approves a submitted learning path.
     */
    @Transactional
    public LearningPathDTO approve(Long pathId, Long approverId) {
        LearningPath lp = getLpOrThrow(pathId);
        if (!"PENDING_REVIEW".equals(lp.getApprovalStatus())) {
            throw new BusinessException("Only paths in PENDING_REVIEW can be approved");
        }
        User approver = userRepository.findById(approverId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", approverId));
        lp.setApprovalStatus("APPROVED");
        lp.setApprovedByUser(approver);
        log.info("Learning path {} approved by user {}", pathId, approverId);
        return LearningPathMapper.toDTO(learningPathRepository.save(lp));
    }

    /**
     * US03: Admin/manager rejects a submitted learning path.
     */
    @Transactional
    public LearningPathDTO reject(Long pathId, Long reviewerId) {
        LearningPath lp = getLpOrThrow(pathId);
        if (!"PENDING_REVIEW".equals(lp.getApprovalStatus())) {
            throw new BusinessException("Only paths in PENDING_REVIEW can be rejected");
        }
        lp.setApprovalStatus("REJECTED");
        log.info("Learning path {} rejected by user {}", pathId, reviewerId);
        return LearningPathMapper.toDTO(learningPathRepository.save(lp));
    }

    /**
     * US03: Update items on an existing learning path.
     * Bumps pathVersion and resets approval to DRAFT so the change
     * is visible to reviewers.
     */
    @Transactional
    public LearningPathDTO updateItems(Long pathId, List<Long> courseIds) {
        LearningPath lp = getLpOrThrow(pathId);

        // Clear old items and rebuild
        lp.getItems().clear();
        List<Course> courses = courseRepository.findAllById(courseIds);
        for (int i = 0; i < courses.size(); i++) {
            LearningPathItem item = new LearningPathItem();
            item.setLearningPath(lp);
            item.setCourse(courses.get(i));
            item.setOrderIndex(i + 1);
            item.setMandatory(true);
            lp.getItems().add(item);
        }

        // US03: bump version and reset approval
        lp.setPathVersion(lp.getPathVersion() + 1);
        lp.setApprovalStatus("DRAFT");

        log.info("Learning path {} updated to version {}", pathId, lp.getPathVersion());
        return LearningPathMapper.toDTO(learningPathRepository.save(lp));
    }

    @Transactional
    public LearningPathDTO deactivate(Long id) {
        LearningPath lp = getLpOrThrow(id);
        lp.setActive(false);
        return LearningPathMapper.toDTO(learningPathRepository.save(lp));
    }

    // ─────────────────────────────────────────────────────────────────────
    // Private helpers
    // ─────────────────────────────────────────────────────────────────────

    private LearningPath getLpOrThrow(Long id) {
        return learningPathRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("LearningPath", "id", id));
    }

    /**
     * US03: Calculates how many items in this learning path the given user
     * has completed, and builds a completion percentage.
     *
     * Logic: an item is "completed" when the user has a COMPLETED enrollment
     * for any session of that item's course.
     */
    private LearningPathDTO enrichWithCompletion(LearningPath lp, Long userId) {
        if (lp.getItems().isEmpty()) {
            return LearningPathMapper.toDTO(lp, 100.0, 0);
        }

        // Collect all courseIds in this path
        Set<Long> pathCourseIds = lp.getItems().stream()
                .map(i -> i.getCourse().getId())
                .collect(Collectors.toSet());

        // Find the user's completed course IDs
        Set<Long> completedCourseIds = enrollmentRepository
                .findByUserIdAndStatus(userId, EnrollmentStatus.COMPLETED)
                .stream()
                .map(e -> e.getSession().getCourse().getId())
                .collect(Collectors.toSet());

        long completed = pathCourseIds.stream()
                .filter(completedCourseIds::contains)
                .count();

        double pct = (completed * 100.0) / lp.getItems().size();

        return LearningPathMapper.toDTO(lp, Math.round(pct * 100.0) / 100.0, (int) completed);
    }
}

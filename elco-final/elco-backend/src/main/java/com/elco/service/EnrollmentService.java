package com.elco.service;

import com.elco.common.PagedResponse;
import com.elco.dto.enrollment.CompleteEnrollmentRequest;
import com.elco.dto.enrollment.EnrollRequest;
import com.elco.dto.enrollment.EnrollmentDTO;
import com.elco.entity.*;
import com.elco.entity.enums.EnrollmentStatus;
import com.elco.entity.enums.EventType;
import com.elco.entity.enums.SessionStatus;
import com.elco.exception.BusinessException;
import com.elco.exception.DuplicateEnrollmentException;
import com.elco.exception.ResourceNotFoundException;
import com.elco.mapper.EnrollmentMapper;
import com.elco.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EnrollmentService {

    private final EnrollmentRepository enrollmentRepository;
    private final WaitlistRepository waitlistRepository;
    private final CourseSessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final CertificationService certificationService;
    private final LearningEventService eventService;
    private final AuditService auditService;

    /**
     * US05: @Lazy breaks the circular dependency:
     *   EnrollmentService → ComplianceService → EnrollmentRepository → EnrollmentService
     * ComplianceService is only called from completeEnrollment(), never during construction.
     */
    @Lazy
    private final ComplianceService complianceService;

    @Transactional
    public EnrollmentDTO enroll(Long userId, EnrollRequest req) {
        Long sessionId = req.getSessionId();

        if (enrollmentRepository.existsByUserIdAndSessionId(userId, sessionId)
                || waitlistRepository.existsByUserIdAndSessionId(userId, sessionId)) {
            throw new DuplicateEnrollmentException(userId, sessionId);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        CourseSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session", "id", sessionId));

        if (session.getStatus() == SessionStatus.CANCELLED)
            throw new BusinessException("Cannot enroll in a cancelled session");
        if (session.getStatus() == SessionStatus.COMPLETED)
            throw new BusinessException("Cannot enroll in a completed session");

        if (session.hasAvailableSeats()) {
            Enrollment enrollment = new Enrollment();
            enrollment.setUser(user);
            enrollment.setSession(session);
            enrollment.setStatus(EnrollmentStatus.ENROLLED);
            enrollment.setEnrolledAt(LocalDateTime.now());

            session.setEnrolledCount(session.getEnrolledCount() + 1);
            sessionRepository.save(session);

            Enrollment saved = enrollmentRepository.save(enrollment);

            eventService.logEvent(userId, EventType.ENROLLED,
                    session.getCourse().getId(), sessionId, "Enrolled in session");
            auditService.log("ENROLL", "Session", String.valueOf(sessionId),
                    "User " + userId + " enrolled in session " + sessionId);

            log.info("User {} enrolled in session {}", userId, sessionId);
            return EnrollmentMapper.toDTO(saved);
        } else {
            int position = waitlistRepository.findMaxPositionBySessionId(sessionId)
                    .map(p -> p + 1).orElse(1);

            Waitlist waitlist = new Waitlist();
            waitlist.setUser(user);
            waitlist.setSession(session);
            waitlist.setPosition(position);
            waitlistRepository.save(waitlist);

            eventService.logEvent(userId, EventType.WAITLISTED,
                    session.getCourse().getId(), sessionId, "Waitlisted position " + position);

            EnrollmentDTO dto = new EnrollmentDTO();
            dto.setUserId(userId);
            dto.setSessionId(sessionId);
            dto.setCourseId(session.getCourse().getId());
            dto.setCourseTitle(session.getCourse().getTitle());
            dto.setStatus(EnrollmentStatus.WAITLISTED);
            dto.setWaitlistPosition(position);
            log.info("User {} added to waitlist (pos {}) for session {}", userId, position, sessionId);
            return dto;
        }
    }

    @Transactional
    public EnrollmentDTO completeEnrollment(Long enrollmentId, CompleteEnrollmentRequest req) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment", "id", enrollmentId));

        if (enrollment.getStatus() == EnrollmentStatus.CANCELLED)
            throw new BusinessException("Cannot complete a cancelled enrollment");

        enrollment.setStatus(EnrollmentStatus.COMPLETED);
        enrollment.setCompletedAt(LocalDateTime.now());
        enrollment.setCompletionScore(req.getCompletionScore());
        enrollment.setFeedback(req.getFeedback());

        Enrollment saved = enrollmentRepository.save(enrollment);

        Long userId   = enrollment.getUser().getId();
        Long courseId = enrollment.getSession().getCourse().getId();

        eventService.logEvent(userId, EventType.COMPLETED, courseId,
                enrollment.getSession().getId(),
                "Completed with score: " + req.getCompletionScore());

        certificationService.issueIfEligible(userId, courseId, req.getCompletionScore());

        // ── US05: update compliance status + generate digital signature ───
        complianceService.markCompliant(userId, courseId,
                enrollment.getCompletedAt(), req.getCompletionScore());
        // ─────────────────────────────────────────────────────────────────

        auditService.log("COMPLETE", "Enrollment", String.valueOf(enrollmentId),
                "Enrollment " + enrollmentId + " completed with score " + req.getCompletionScore());

        return EnrollmentMapper.toDTO(saved);
    }

    @Transactional
    public EnrollmentDTO cancelEnrollment(Long enrollmentId, Long requestingUserId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment", "id", enrollmentId));

        if (!enrollment.getUser().getId().equals(requestingUserId))
            throw new BusinessException("You can only cancel your own enrollments");
        if (enrollment.getStatus() == EnrollmentStatus.COMPLETED)
            throw new BusinessException("Cannot cancel a completed enrollment");

        enrollment.setStatus(EnrollmentStatus.CANCELLED);
        enrollment.setCancelledAt(LocalDateTime.now());

        CourseSession session = enrollment.getSession();
        session.setEnrolledCount(Math.max(0, session.getEnrolledCount() - 1));
        sessionRepository.save(session);

        promoteFromWaitlist(session);

        eventService.logEvent(requestingUserId, EventType.CANCELLED,
                session.getCourse().getId(), session.getId(), "Enrollment cancelled");

        return EnrollmentMapper.toDTO(enrollmentRepository.save(enrollment));
    }

    private void promoteFromWaitlist(CourseSession session) {
        List<Waitlist> waitlisted = waitlistRepository.findBySessionIdOrderByPositionAsc(session.getId());
        if (!waitlisted.isEmpty() && session.hasAvailableSeats()) {
            Waitlist first = waitlisted.get(0);

            Enrollment newEnrollment = new Enrollment();
            newEnrollment.setUser(first.getUser());
            newEnrollment.setSession(session);
            newEnrollment.setStatus(EnrollmentStatus.ENROLLED);
            newEnrollment.setEnrolledAt(LocalDateTime.now());
            enrollmentRepository.save(newEnrollment);

            session.setEnrolledCount(session.getEnrolledCount() + 1);
            sessionRepository.save(session);
            waitlistRepository.delete(first);

            eventService.logEvent(first.getUser().getId(), EventType.ENROLLED,
                    session.getCourse().getId(), session.getId(), "Promoted from waitlist");

            log.info("User {} promoted from waitlist to enrolled for session {}",
                    first.getUser().getId(), session.getId());
        }
    }

    public PagedResponse<EnrollmentDTO> getUserEnrollments(Long userId, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("enrolledAt").descending());
        Page<Enrollment> enrollments = enrollmentRepository.findByUserId(userId, pageable);
        return PagedResponse.from(enrollments.map(EnrollmentMapper::toDTO));
    }

    public PagedResponse<EnrollmentDTO> getSessionEnrollments(Long sessionId, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("enrolledAt").ascending());
        Page<Enrollment> enrollments = enrollmentRepository.findBySessionId(sessionId, pageable);
        return PagedResponse.from(enrollments.map(EnrollmentMapper::toDTO));
    }

    public List<EnrollmentDTO> getUserActiveEnrollments(Long userId) {
        return enrollmentRepository.findByUserIdAndStatus(userId, EnrollmentStatus.ENROLLED)
                .stream().map(EnrollmentMapper::toDTO).collect(Collectors.toList());
    }
}

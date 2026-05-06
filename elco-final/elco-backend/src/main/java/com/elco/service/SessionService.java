package com.elco.service;

import com.elco.common.PagedResponse;
import com.elco.dto.session.*;
import com.elco.entity.*;
import com.elco.entity.enums.AttendanceStatus;
import com.elco.entity.enums.SessionStatus;
import com.elco.exception.BusinessException;
import com.elco.exception.ResourceNotFoundException;
import com.elco.mapper.SessionMapper;
import com.elco.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SessionService {

    private final CourseSessionRepository sessionRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final SessionTemplateRepository templateRepository;
    private final AttendanceRecordRepository attendanceRepository;
    private final SessionSurveyRepository surveyRepository;
    private final EmailService emailService;
    private final EnrollmentRepository enrollmentRepository;

    // ── Queries ──────────────────────────────────────────────────────────

    public PagedResponse<SessionDTO> getSessionsByCourse(Long courseId, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("startDate").ascending());
        Page<CourseSession> sessions = sessionRepository.findByCourseId(courseId, pageable);
        return PagedResponse.from(sessions.map(s -> enrichDTO(s)));
    }

    public SessionDTO getSessionById(Long id) {
        CourseSession session = sessionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Session", "id", id));
        return enrichDTO(session);
    }

    public List<SessionDTO> getUpcomingSessions(Long courseId) {
        return sessionRepository.findUpcomingByCourseId(courseId, LocalDateTime.now())
                .stream().map(this::enrichDTO).collect(Collectors.toList());
    }

    public List<SessionDTO> getAllUpcomingSessions() {
        return sessionRepository.findScheduledBetween(LocalDateTime.now(), LocalDateTime.now().plusMonths(3))
                .stream().map(this::enrichDTO).collect(Collectors.toList());
    }

    public PagedResponse<SessionDTO> getInstructorSessions(Long instructorId, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("startDate").ascending());
        return PagedResponse.from(sessionRepository.findByInstructorId(instructorId, pageable)
                .map(this::enrichDTO));
    }

    private SessionDTO enrichDTO(CourseSession s) {
        Double avg = surveyRepository.avgOverallRatingBySession(s.getId());
        int count = surveyRepository.countBySessionId(s.getId());
        return SessionMapper.toDTO(s, avg, count);
    }

    // ── Session CRUD ─────────────────────────────────────────────────────

    @Transactional
    public SessionDTO createSession(CreateSessionRequest req) {
        if (req.getEndDate() != null && req.getStartDate() != null
                && req.getEndDate().isBefore(req.getStartDate())) {
            throw new BusinessException("End date must be after start date");
        }

        Course course = courseRepository.findById(req.getCourseId())
                .orElseThrow(() -> new ResourceNotFoundException("Course", "id", req.getCourseId()));

        CourseSession session = new CourseSession();
        session.setCourse(course);
        session.setStartDate(req.getStartDate());
        session.setEndDate(req.getEndDate());
        session.setLocation(req.getLocation());
        session.setVirtual(req.isVirtual());
        session.setVirtualLink(req.getVirtualLink());
        session.setCapacity(req.getCapacity());
        session.setNotes(req.getNotes());
        session.setStatus(SessionStatus.SCHEDULED);

        // US08 AC1: apply template defaults, then override with explicit values
        if (req.getTemplateId() != null) {
            SessionTemplate template = templateRepository.findById(req.getTemplateId())
                    .orElseThrow(() -> new ResourceNotFoundException("SessionTemplate", "id", req.getTemplateId()));
            session.setTemplate(template);
            session.setAgenda(template.getAgenda());
            session.setMaterials(template.getMaterials());
            if (session.getLocation() == null) session.setLocation(template.getDefaultLocation());
        }
        // explicit overrides beat template
        if (req.getAgenda() != null) session.setAgenda(req.getAgenda());
        if (req.getMaterials() != null) session.setMaterials(req.getMaterials());

        if (req.getInstructorId() != null) {
            User instructor = userRepository.findById(req.getInstructorId())
                    .orElseThrow(() -> new ResourceNotFoundException("Instructor", "id", req.getInstructorId()));
            session.setInstructor(instructor);
        }

        return enrichDTO(sessionRepository.save(session));
    }

    @Transactional
    public SessionDTO cancelSession(Long id) {
        CourseSession session = sessionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Session", "id", id));
        if (session.getStatus() == SessionStatus.COMPLETED) {
            throw new BusinessException("Cannot cancel a completed session");
        }
        session.setStatus(SessionStatus.CANCELLED);
        return enrichDTO(sessionRepository.save(session));
    }

    @Transactional
    public SessionDTO completeSession(Long id) {
        CourseSession session = sessionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Session", "id", id));
        session.setStatus(SessionStatus.COMPLETED);
        sessionRepository.save(session);
        // auto-send survey after completion
        sendSurveys(session);
        return enrichDTO(session);
    }

    // ── US08 AC1: Templates ──────────────────────────────────────────────

    public List<SessionTemplateDTO> getAllTemplates() {
        return templateRepository.findByActiveTrue()
                .stream().map(SessionMapper::toTemplateDTO).collect(Collectors.toList());
    }

    public SessionTemplateDTO getTemplate(Long id) {
        return SessionMapper.toTemplateDTO(templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SessionTemplate", "id", id)));
    }

    @Transactional
    public SessionTemplateDTO createTemplate(CreateSessionTemplateRequest req) {
        SessionTemplate t = new SessionTemplate();
        t.setName(req.getName());
        t.setDescription(req.getDescription());
        t.setAgenda(req.getAgenda());
        t.setMaterials(req.getMaterials());
        t.setDefaultCapacity(req.getDefaultCapacity());
        t.setDefaultDurationHours(req.getDefaultDurationHours());
        t.setVirtual(req.isVirtual());
        t.setDefaultLocation(req.getDefaultLocation());
        t.setNotes(req.getNotes());
        return SessionMapper.toTemplateDTO(templateRepository.save(t));
    }

    @Transactional
    public SessionTemplateDTO updateTemplate(Long id, CreateSessionTemplateRequest req) {
        SessionTemplate t = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SessionTemplate", "id", id));
        t.setName(req.getName());
        t.setDescription(req.getDescription());
        t.setAgenda(req.getAgenda());
        t.setMaterials(req.getMaterials());
        t.setDefaultCapacity(req.getDefaultCapacity());
        t.setDefaultDurationHours(req.getDefaultDurationHours());
        t.setVirtual(req.isVirtual());
        t.setDefaultLocation(req.getDefaultLocation());
        t.setNotes(req.getNotes());
        return SessionMapper.toTemplateDTO(templateRepository.save(t));
    }

    @Transactional
    public void deleteTemplate(Long id) {
        SessionTemplate t = templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SessionTemplate", "id", id));
        t.setActive(false);
        templateRepository.save(t);
    }

    // ── US08 AC2: QR/One-Time Attendance Codes ───────────────────────────

    @Transactional
    public SessionDTO generateAttendanceCode(Long sessionId) {
        CourseSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session", "id", sessionId));
        if (session.getStatus() == SessionStatus.CANCELLED) {
            throw new BusinessException("Cannot generate code for a cancelled session");
        }
        // generate a short alphanumeric one-time code
        String code = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        session.setAttendanceCode(code);
        session.setAttendanceCodeExpiresAt(LocalDateTime.now().plusHours(24));
        return enrichDTO(sessionRepository.save(session));
    }

    @Transactional
    public AttendanceDTO checkInWithCode(Long sessionId, Long userId, String code) {
        CourseSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session", "id", sessionId));

        if (session.getAttendanceCode() == null || !session.getAttendanceCode().equals(code)) {
            throw new BusinessException("Invalid attendance code");
        }
        if (session.getAttendanceCodeExpiresAt() != null
                && LocalDateTime.now().isAfter(session.getAttendanceCodeExpiresAt())) {
            throw new BusinessException("Attendance code has expired");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        AttendanceRecord record = attendanceRepository
                .findBySessionIdAndUserId(sessionId, userId)
                .orElseGet(() -> {
                    AttendanceRecord r = new AttendanceRecord();
                    r.setSession(session);
                    r.setUser(user);
                    return r;
                });

        record.setStatus(AttendanceStatus.PRESENT);
        record.setCheckedInAt(LocalDateTime.now());
        record.setQrCodeUsed(code);

        return SessionMapper.toAttendanceDTO(attendanceRepository.save(record));
    }

    /** Instructor manually marks attendance for a learner (including LATE / NO_SHOW) */
    @Transactional
    public AttendanceDTO markAttendance(Long sessionId, MarkAttendanceRequest req) {
        CourseSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session", "id", sessionId));
        User user = userRepository.findById(req.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", req.getUserId()));

        AttendanceRecord record = attendanceRepository
                .findBySessionIdAndUserId(sessionId, req.getUserId())
                .orElseGet(() -> {
                    AttendanceRecord r = new AttendanceRecord();
                    r.setSession(session);
                    r.setUser(user);
                    return r;
                });

        record.setStatus(req.getStatus());
        record.setNotes(req.getNotes());
        if (req.getStatus() == AttendanceStatus.PRESENT || req.getStatus() == AttendanceStatus.LATE) {
            if (record.getCheckedInAt() == null) record.setCheckedInAt(LocalDateTime.now());
        }

        return SessionMapper.toAttendanceDTO(attendanceRepository.save(record));
    }

    public List<AttendanceDTO> getAttendance(Long sessionId) {
        return attendanceRepository.findBySessionId(sessionId)
                .stream().map(SessionMapper::toAttendanceDTO).collect(Collectors.toList());
    }

    // ── US08 AC3: Post-Session Surveys ───────────────────────────────────

    @Transactional
    public void sendSurveysForSession(Long sessionId) {
        CourseSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session", "id", sessionId));
        sendSurveys(session);
    }

    @Async
    void sendSurveys(CourseSession session) {
        if (session.isSurveySent()) {
            log.info("Surveys already sent for session {}", session.getId());
            return;
        }
        // fetch enrolled & present users
        List<User> recipients = enrollmentRepository.findBySessionId(session.getId())
                .stream()
                .map(e -> e.getUser())
                .collect(Collectors.toList());

        for (User user : recipients) {
            if (surveyRepository.existsBySessionIdAndRespondentId(session.getId(), user.getId())) continue;

            // create placeholder survey entry with unique token
            SessionSurvey survey = new SessionSurvey();
            survey.setSession(session);
            survey.setRespondent(user);
            survey.setOverallRating(0); // 0 = not yet submitted
            survey.setSurveyToken(UUID.randomUUID().toString());
            surveyRepository.save(survey);

            // send email notification
            try {
                emailService.sendSessionSurveyEmail(
                        user.getEmail(), user.getFullName(),
                        session.getCourse().getTitle(),
                        session.getStartDate().toLocalDate().toString(),
                        survey.getSurveyToken());
            } catch (Exception ex) {
                log.warn("Failed to send survey email to {}: {}", user.getEmail(), ex.getMessage());
            }
        }

        session.setSurveySent(true);
        session.setSurveySentAt(LocalDateTime.now());
        sessionRepository.save(session);
        log.info("Surveys dispatched for session {}", session.getId());
    }

    @Transactional
    public SessionSurvey submitSurvey(SurveySubmitRequest req) {
        SessionSurvey survey = surveyRepository.findBySurveyToken(req.getSurveyToken())
                .orElseThrow(() -> new ResourceNotFoundException("Survey", "token", req.getSurveyToken()));
        if (survey.getSubmittedAt() != null) {
            throw new BusinessException("Survey already submitted");
        }
        survey.setOverallRating(req.getOverallRating());
        survey.setContentRating(req.getContentRating());
        survey.setInstructorRating(req.getInstructorRating());
        survey.setPaceRating(req.getPaceRating());
        survey.setWouldRecommend(req.getWouldRecommend());
        survey.setOpenFeedback(req.getOpenFeedback());
        survey.setSubmittedAt(LocalDateTime.now());
        return surveyRepository.save(survey);
    }

    public SurveyResultDTO getSurveyResults(Long sessionId) {
        CourseSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session", "id", sessionId));

        List<SessionSurvey> responses = surveyRepository.findBySessionId(sessionId)
                .stream().filter(s -> s.getSubmittedAt() != null).collect(Collectors.toList());

        double avgOverall = responses.stream().mapToInt(SessionSurvey::getOverallRating).average().orElse(0);
        double avgContent = responses.stream().filter(s -> s.getContentRating() != null)
                .mapToInt(SessionSurvey::getContentRating).average().orElse(0);
        double avgInstructor = responses.stream().filter(s -> s.getInstructorRating() != null)
                .mapToInt(SessionSurvey::getInstructorRating).average().orElse(0);
        double avgPace = responses.stream().filter(s -> s.getPaceRating() != null)
                .mapToInt(SessionSurvey::getPaceRating).average().orElse(0);
        long wouldRecommend = responses.stream()
                .filter(s -> Boolean.TRUE.equals(s.getWouldRecommend())).count();
        List<String> feedbacks = responses.stream()
                .filter(s -> s.getOpenFeedback() != null && !s.getOpenFeedback().isBlank())
                .map(SessionSurvey::getOpenFeedback).collect(Collectors.toList());

        return SurveyResultDTO.builder()
                .sessionId(sessionId)
                .sessionTitle(session.getCourse().getTitle())
                .responseCount(responses.size())
                .avgOverallRating(Math.round(avgOverall * 10.0) / 10.0)
                .avgContentRating(Math.round(avgContent * 10.0) / 10.0)
                .avgInstructorRating(Math.round(avgInstructor * 10.0) / 10.0)
                .avgPaceRating(Math.round(avgPace * 10.0) / 10.0)
                .wouldRecommendCount(wouldRecommend)
                .openFeedbacks(feedbacks)
                .build();
    }
}

package com.elco.service;

import com.elco.dto.assessment.AssessmentDTOs.*;
import com.elco.entity.*;
import com.elco.entity.enums.*;
import com.elco.exception.BusinessException;
import com.elco.exception.ResourceNotFoundException;
import com.elco.repository.*;
import com.elco.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AssessmentService {

    private final QuizRepository quizRepo;
    private final QuestionRepository questionRepo;
    private final QuizAttemptRepository attemptRepo;
    private final ProctoringIncidentRepository incidentRepo;
    private final UserRepository userRepo;
    private final CourseRepository courseRepo;
    private final AuditService auditService;

    // ── US06 AC1: Quiz & Question Bank Management ─────────────────────────────

    public List<QuizDTO> getQuizzesForCourse(Long courseId) {
        return quizRepo.findByCourseIdAndActiveTrue(courseId).stream()
                .map(this::toQuizDTO).collect(Collectors.toList());
    }

    public QuizDTO getQuiz(Long quizId) {
        return toQuizDTO(findQuiz(quizId));
    }

    @Transactional
    public QuizDTO createQuiz(CreateQuizRequest req) {
        Course course = courseRepo.findById(req.getCourseId())
                .orElseThrow(() -> new ResourceNotFoundException("Course", "id", req.getCourseId()));
        Quiz quiz = new Quiz();
        quiz.setCourse(course);
        applyQuizFields(quiz, req);
        Quiz saved = quizRepo.save(quiz);
        auditService.log("CREATE_QUIZ", "Quiz", String.valueOf(saved.getId()),
                "Quiz '" + req.getTitle() + "' created by " + currentUsername());
        return toQuizDTO(saved);
    }

    @Transactional
    public QuizDTO updateQuiz(Long quizId, CreateQuizRequest req) {
        Quiz quiz = findQuiz(quizId);
        applyQuizFields(quiz, req);
        return toQuizDTO(quizRepo.save(quiz));
    }

    @Transactional
    public void deleteQuiz(Long quizId) {
        Quiz quiz = findQuiz(quizId);
        quiz.setActive(false);
        quizRepo.save(quiz);
    }

    // ── US06 AC1: Questions ───────────────────────────────────────────────────

    public List<QuestionDTO> getQuestions(Long quizId) {
        return questionRepo.findByQuizIdAndActiveTrue(quizId).stream()
                .map(this::toQuestionDTO).collect(Collectors.toList());
    }

    @Transactional
    public QuestionDTO addQuestion(Long quizId, CreateQuestionRequest req) {
        Quiz quiz = findQuiz(quizId);
        Question q = new Question();
        q.setQuiz(quiz);
        q.setQuestionType(req.getQuestionType());
        q.setStem(req.getStem());
        q.setBankTag(req.getBankTag());
        q.setPoints(req.getPoints() > 0 ? req.getPoints() : 1);
        q.setExplanation(req.getExplanation());
        if (req.getOptions() != null) {
            int order = 1;
            for (CreateAnswerOptionRequest opt : req.getOptions()) {
                AnswerOption ao = new AnswerOption();
                ao.setQuestion(q);
                ao.setOptionText(opt.getOptionText());
                ao.setCorrect(opt.isCorrect());
                ao.setDisplayOrder(opt.getDisplayOrder() > 0 ? opt.getDisplayOrder() : order++);
                q.getOptions().add(ao);
            }
        }
        return toQuestionDTO(questionRepo.save(q));
    }

    @Transactional
    public void deleteQuestion(Long questionId) {
        Question q = questionRepo.findById(questionId)
                .orElseThrow(() -> new ResourceNotFoundException("Question", "id", questionId));
        q.setActive(false);
        questionRepo.save(q);
    }

    // ── US06 AC1+AC2: Attempt Lifecycle ──────────────────────────────────────

    @Transactional
    public QuizAttemptDTO startAttempt(Long quizId, Long userId) {
        Quiz quiz = findQuiz(quizId);

        // Enforce max attempts
        if (quiz.getMaxAttempts() > 0) {
            long used = attemptRepo.countByUserIdAndQuizId(userId, quizId);
            if (used >= quiz.getMaxAttempts()) {
                throw new BusinessException("Maximum attempt limit (" + quiz.getMaxAttempts() + ") reached");
            }
        }

        // No existing IN_PROGRESS attempt
        attemptRepo.findByUserIdAndQuizIdAndStatus(userId, quizId, AttemptStatus.IN_PROGRESS)
                .ifPresent(a -> { throw new BusinessException("You already have an attempt in progress"); });

        // US06 AC2: proctored quiz requires identity confirmation
        if (quiz.isProctoringEnabled()) {
            throw new BusinessException("This quiz requires identity confirmation before starting. " +
                    "Please use the start-proctored endpoint.");
        }

        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        return createAndStartAttempt(quiz, user, false, null);
    }

    /** US06 AC2: Start a proctored attempt after identity is confirmed. */
    @Transactional
    public QuizAttemptDTO startProctoredAttempt(Long quizId, Long userId, IdentityConfirmRequest req) {
        Quiz quiz = findQuiz(quizId);
        if (!quiz.isProctoringEnabled()) {
            throw new BusinessException("This quiz does not require proctoring");
        }

        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        String expected = user.getFullName().trim().toLowerCase();
        String given    = req.getFullName() == null ? "" : req.getFullName().trim().toLowerCase();
        boolean identityOk = expected.equals(given);

        if (!identityOk) {
            auditService.log("IDENTITY_MISMATCH", "QuizAttempt", "quizId=" + quizId,
                    "User " + userId + " gave name '" + req.getFullName() + "', expected '" + user.getFullName() + "'");
        }

        QuizAttempt attempt = buildAttempt(quiz, user, true, req.getFullName());

        if (!identityOk) {
            ProctoringIncident inc = new ProctoringIncident();
            inc.setAttempt(attempt);
            inc.setIncidentType(IncidentType.IDENTITY_MISMATCH);
            inc.setDescription("Name given: '" + req.getFullName() + "' — expected: '" + user.getFullName() + "'");
            inc.setSeverity("HIGH");
            inc.setAutoDetected(true);
            attempt.getIncidents().add(inc);
            attempt.setHasIncident(true);
            attempt.setStatus(AttemptStatus.FLAGGED);
        }

        QuizAttempt saved = attemptRepo.save(attempt);
        auditService.log("START_PROCTORED_ATTEMPT", "QuizAttempt", String.valueOf(saved.getId()),
                "Proctored attempt by " + user.getFullName() + ", identity ok=" + identityOk);
        return toAttemptDTO(saved, true);
    }

    private QuizAttemptDTO createAndStartAttempt(Quiz quiz, User user,
                                                  boolean identityConfirmed, String identityName) {
        QuizAttempt attempt = buildAttempt(quiz, user, identityConfirmed, identityName);
        QuizAttempt saved = attemptRepo.save(attempt);
        auditService.log("START_ATTEMPT", "QuizAttempt", String.valueOf(saved.getId()),
                "Attempt #" + saved.getAttemptNumber() + " started by " + user.getFullName());
        return toAttemptDTO(saved, true);
    }

    private QuizAttempt buildAttempt(Quiz quiz, User user, boolean identityConfirmed, String identityName) {
        long prevCount = attemptRepo.countByUserIdAndQuizId(user.getId(), quiz.getId());
        QuizAttempt attempt = new QuizAttempt();
        attempt.setQuiz(quiz);
        attempt.setUser(user);
        attempt.setStatus(AttemptStatus.IN_PROGRESS);
        attempt.setAttemptNumber((int) prevCount + 1);
        attempt.setStartedAt(LocalDateTime.now());
        attempt.setIdentityConfirmed(identityConfirmed);
        attempt.setIdentityConfirmedAt(identityConfirmed ? LocalDateTime.now() : null);
        attempt.setIdentityNameGiven(identityName);
        if (quiz.getTimeLimitMinutes() > 0) {
            attempt.setDeadlineAt(LocalDateTime.now().plusMinutes(quiz.getTimeLimitMinutes()));
        }

        // US06 AC1: Randomise question selection from bank
        // FIX: No longer using FUNCTION('RAND') in JPQL (H2 incompatible).
        // Instead fetch all active questions and shuffle in Java.
        List<Question> bank = questionRepo.findByQuizIdAndActiveTrue(quiz.getId());
        Collections.shuffle(bank); // Java-level shuffle — works on all DB vendors
        int n = Math.min(quiz.getQuestionsPerAttempt(), bank.size());
        List<Long> sequence = bank.subList(0, n).stream().map(Question::getId).collect(Collectors.toList());
        attempt.setQuestionSequence(sequence.stream().map(String::valueOf)
                .collect(Collectors.joining(",")));
        return attempt;
    }

    /** US06 AC1+AC3: Submit answers, auto-grade, lock result with SHA-256 hash. */
    @Transactional
    public QuizAttemptDTO submitAttempt(Long attemptId, Long userId, SubmitAttemptRequest req) {
        QuizAttempt attempt = findAttempt(attemptId);
        if (!attempt.getUser().getId().equals(userId)) throw new BusinessException("Not your attempt");
        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS && attempt.getStatus() != AttemptStatus.FLAGGED) {
            throw new BusinessException("Attempt is not in progress");
        }

        if (attempt.getDeadlineAt() != null && LocalDateTime.now().isAfter(attempt.getDeadlineAt())) {
            flagIncidentInternal(attempt, IncidentType.TIME_EXCEEDED,
                    "Submission received after time limit expired", "HIGH", true);
        }

        Map<Long, Question> questionMap = new HashMap<>();
        if (attempt.getQuestionSequence() != null) {
            for (String idStr : attempt.getQuestionSequence().split(",")) {
                Long qId = Long.parseLong(idStr.trim());
                questionRepo.findById(qId).ifPresent(q -> questionMap.put(qId, q));
            }
        }

        int rawScore = 0, maxScore = 0;
        for (AnswerSubmission sub : req.getAnswers()) {
            Question q = questionMap.get(sub.getQuestionId());
            if (q == null) continue;
            AttemptAnswer aa = new AttemptAnswer();
            aa.setAttempt(attempt); aa.setQuestion(q);
            aa.setSelectedOptionIds(sub.getSelectedOptionIds());
            aa.setTextAnswer(sub.getTextAnswer());
            int awarded = 0; boolean correct = false;
            if (q.getQuestionType() != QuestionType.SHORT_ANSWER) {
                correct = isCorrect(q, sub.getSelectedOptionIds());
                awarded = correct ? q.getPoints() : 0;
            }
            aa.setCorrect(correct); aa.setPointsAwarded(awarded);
            attempt.getAnswers().add(aa);
            rawScore += awarded; maxScore += q.getPoints();
        }

        attempt.setRawScore(rawScore); attempt.setMaxScore(maxScore);
        double pct = maxScore == 0 ? 0.0 : Math.round((rawScore * 100.0 / maxScore) * 10.0) / 10.0;
        attempt.setScorePercent(pct);
        attempt.setPassed(pct >= attempt.getQuiz().getPassScorePercent());
        attempt.setSubmittedAt(LocalDateTime.now());
        attempt.setStatus(attempt.isHasIncident() ? AttemptStatus.FLAGGED : AttemptStatus.GRADED);
        attempt.setResultHash(computeHash(attempt));

        QuizAttempt saved = attemptRepo.save(attempt);
        auditService.log("SUBMIT_ATTEMPT", "QuizAttempt", String.valueOf(saved.getId()),
                String.format("score=%.1f%% passed=%s hash=%s", pct, saved.getPassed(), saved.getResultHash()));
        return toAttemptDTO(saved, false);
    }

    private boolean isCorrect(Question q, String selectedIds) {
        if (selectedIds == null || selectedIds.isBlank()) return false;
        Set<Long> selected = Arrays.stream(selectedIds.split(","))
                .map(String::trim).filter(s -> !s.isEmpty())
                .map(Long::parseLong).collect(Collectors.toSet());
        Set<Long> correct = q.getOptions().stream()
                .filter(AnswerOption::isCorrect).map(AnswerOption::getId).collect(Collectors.toSet());
        return selected.equals(correct);
    }

    // ── US06 AC2: Proctoring Incidents ────────────────────────────────────────

    @Transactional
    public ProctoringIncidentDTO flagIncident(FlagIncidentRequest req) {
        QuizAttempt attempt = findAttempt(req.getAttemptId());
        ProctoringIncident inc = flagIncidentInternal(attempt, req.getIncidentType(),
                req.getDescription(), req.getSeverity(), false);
        attemptRepo.save(attempt);
        auditService.log("FLAG_INCIDENT", "ProctoringIncident", String.valueOf(inc.getId()),
                req.getIncidentType() + " on attempt " + req.getAttemptId() + " by " + currentUsername());
        return toIncidentDTO(inc);
    }

    private ProctoringIncident flagIncidentInternal(QuizAttempt attempt, IncidentType type,
                                                     String description, String severity, boolean auto) {
        ProctoringIncident inc = new ProctoringIncident();
        inc.setAttempt(attempt); inc.setIncidentType(type);
        inc.setDescription(description); inc.setSeverity(severity != null ? severity : "MEDIUM");
        inc.setAutoDetected(auto);
        attempt.getIncidents().add(inc);
        attempt.setHasIncident(true);
        if (attempt.getStatus() == AttemptStatus.GRADED) attempt.setStatus(AttemptStatus.FLAGGED);
        return inc;
    }

    @Transactional
    public ProctoringIncidentDTO resolveIncident(Long incidentId, ResolveIncidentRequest req) {
        ProctoringIncident inc = incidentRepo.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("ProctoringIncident", "id", incidentId));
        inc.setResolved(true); inc.setResolvedAt(LocalDateTime.now());
        inc.setResolvedBy(currentUsername()); inc.setResolutionNotes(req.getResolutionNotes());
        auditService.log("RESOLVE_INCIDENT", "ProctoringIncident", String.valueOf(incidentId),
                "Resolved by " + currentUsername() + ": " + req.getResolutionNotes());
        return toIncidentDTO(incidentRepo.save(inc));
    }

    public Page<ProctoringIncidentDTO> getOpenIncidents(int page, int size) {
        return incidentRepo.findByResolvedFalseOrderByOccurredAtDesc(
                PageRequest.of(page, size)).map(this::toIncidentDTO);
    }

    public List<ProctoringIncidentDTO> getIncidentsForAttempt(Long attemptId) {
        return incidentRepo.findByAttemptIdOrderByOccurredAtAsc(attemptId)
                .stream().map(this::toIncidentDTO).collect(Collectors.toList());
    }

    // ── US06 AC3: Tamper-Evident Result Management ────────────────────────────

    public QuizAttemptDTO getAttempt(Long attemptId) {
        QuizAttempt attempt = findAttempt(attemptId);
        verifyHash(attempt);
        return toAttemptDTO(attempt, false);
    }

    public Page<QuizAttemptDTO> getAttemptsForQuiz(Long quizId, int page, int size) {
        return attemptRepo.findByQuizId(quizId, PageRequest.of(page, size, Sort.by("submittedAt").descending()))
                .map(a -> { verifyHash(a); return toAttemptDTO(a, false); });
    }

    public Page<QuizAttemptDTO> getMyAttempts(Long userId, int page, int size) {
        return attemptRepo.findByUserId(userId, PageRequest.of(page, size, Sort.by("submittedAt").descending()))
                .map(a -> { verifyHash(a); return toAttemptDTO(a, false); });
    }

    @Transactional
    public QuizAttemptDTO invalidateAttempt(Long attemptId, InvalidateAttemptRequest req) {
        QuizAttempt attempt = findAttempt(attemptId);
        if (attempt.getStatus() == AttemptStatus.INVALIDATED)
            throw new BusinessException("Attempt is already invalidated");
        attempt.setStatus(AttemptStatus.INVALIDATED);
        attempt.setInvalidatedAt(LocalDateTime.now());
        attempt.setInvalidatedBy(currentUsername());
        attempt.setInvalidationReason(req.getReason());
        QuizAttempt saved = attemptRepo.save(attempt);
        auditService.log("INVALIDATE_RESULT", "QuizAttempt", String.valueOf(attemptId),
                "Invalidated by " + currentUsername() + " — reason: " + req.getReason());
        return toAttemptDTO(saved, false);
    }

    public boolean verifyResultIntegrity(Long attemptId) {
        return verifyHash(findAttempt(attemptId));
    }

    private boolean verifyHash(QuizAttempt attempt) {
        if (attempt.getResultHash() == null) { attempt.setHashValid(false); return false; }
        String expected = computeHash(attempt);
        boolean valid = expected != null && expected.equals(attempt.getResultHash());
        attempt.setHashValid(valid);
        if (!valid) {
            log.warn("TAMPER DETECTED: Attempt {} hash mismatch!", attempt.getId());
            auditService.log("HASH_MISMATCH", "QuizAttempt", String.valueOf(attempt.getId()),
                    "Result hash mismatch — possible tampering detected");
        }
        return valid;
    }

    private String computeHash(QuizAttempt a) {
        try {
            String input = a.getId() + "|" + a.getUser().getId() + "|" + a.getQuiz().getId()
                    + "|" + a.getRawScore() + "|" + a.getMaxScore() + "|" + a.getSubmittedAt();
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            log.error("Hash computation failed: {}", e.getMessage());
            return null;
        }
    }

    // ── Summary ───────────────────────────────────────────────────────────────

    public AssessmentSummaryDTO getSummary() {
        return AssessmentSummaryDTO.builder()
                .totalQuizzes((int) quizRepo.count())
                .totalAttempts((int) attemptRepo.count())
                .gradedAttempts((int) attemptRepo.countGraded())
                .flaggedAttempts((int) attemptRepo.countFlagged())
                .invalidatedAttempts((int) attemptRepo.countInvalidated())
                .openIncidents(incidentRepo.countOpenIncidents())
                .avgScorePercent(0).avgPassRate(0)
                .build();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Quiz findQuiz(Long id) {
        return quizRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Quiz", "id", id));
    }

    private QuizAttempt findAttempt(Long id) {
        return attemptRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("QuizAttempt", "id", id));
    }

    private void applyQuizFields(Quiz quiz, CreateQuizRequest req) {
        quiz.setTitle(req.getTitle()); quiz.setDescription(req.getDescription());
        quiz.setTimeLimitMinutes(req.getTimeLimitMinutes());
        quiz.setQuestionsPerAttempt(Math.max(1, req.getQuestionsPerAttempt()));
        quiz.setPassScorePercent(req.getPassScorePercent());
        quiz.setMaxAttempts(req.getMaxAttempts()); quiz.setRandomiseOptions(req.isRandomiseOptions());
        quiz.setGrantsCertification(req.isGrantsCertification());
        quiz.setProctoringEnabled(req.isProctoringEnabled());
    }

    private String currentUsername() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal up) return up.getUsername();
        return "system";
    }

    // ── Mappers ───────────────────────────────────────────────────────────────

    private QuizDTO toQuizDTO(Quiz q) {
        return QuizDTO.builder()
                .id(q.getId()).courseId(q.getCourse().getId()).courseTitle(q.getCourse().getTitle())
                .title(q.getTitle()).description(q.getDescription())
                .timeLimitMinutes(q.getTimeLimitMinutes()).questionsPerAttempt(q.getQuestionsPerAttempt())
                .passScorePercent(q.getPassScorePercent()).maxAttempts(q.getMaxAttempts())
                .randomiseOptions(q.isRandomiseOptions()).grantsCertification(q.isGrantsCertification())
                .proctoringEnabled(q.isProctoringEnabled()).active(q.isActive())
                .totalQuestionsInBank((int) q.getQuestions().stream().filter(Question::isActive).count())
                .createdAt(q.getCreatedAt()).build();
    }

    private QuestionDTO toQuestionDTO(Question q) {
        return QuestionDTO.builder()
                .id(q.getId()).quizId(q.getQuiz().getId())
                .questionType(q.getQuestionType()).stem(q.getStem())
                .bankTag(q.getBankTag()).points(q.getPoints())
                .explanation(q.getExplanation()).active(q.isActive())
                .options(q.getOptions().stream().map(o -> AnswerOptionDTO.builder()
                        .id(o.getId()).optionText(o.getOptionText())
                        .correct(o.isCorrect()).displayOrder(o.getDisplayOrder()).build())
                        .collect(Collectors.toList()))
                .build();
    }

    private QuizAttemptDTO toAttemptDTO(QuizAttempt a, boolean includeQuestions) {
        List<DeliveredQuestionDTO> qs = null;
        if (includeQuestions && a.getQuestionSequence() != null) {
            qs = Arrays.stream(a.getQuestionSequence().split(","))
                    .map(String::trim).filter(s -> !s.isEmpty())
                    .map(Long::parseLong)
                    .map(id -> questionRepo.findById(id).orElse(null))
                    .filter(Objects::nonNull)
                    .map(q -> {
                        List<DeliveredOptionDTO> opts = q.getOptions().stream()
                                .map(o -> DeliveredOptionDTO.builder()
                                        .id(o.getId()).optionText(o.getOptionText())
                                        .displayOrder(o.getDisplayOrder()).build())
                                .collect(Collectors.toList());
                        if (a.getQuiz().isRandomiseOptions()) Collections.shuffle(opts);
                        return DeliveredQuestionDTO.builder()
                                .id(q.getId()).questionType(q.getQuestionType())
                                .stem(q.getStem()).points(q.getPoints())
                                .options(opts).build();
                    }).collect(Collectors.toList());
        }

        List<AttemptAnswerDTO> answers = null;
        if (!includeQuestions && !a.getAnswers().isEmpty()) {
            answers = a.getAnswers().stream().map(ans -> AttemptAnswerDTO.builder()
                    .questionId(ans.getQuestion().getId())
                    .questionStem(ans.getQuestion().getStem())
                    .selectedOptionIds(ans.getSelectedOptionIds())
                    .textAnswer(ans.getTextAnswer())
                    .pointsAwarded(ans.getPointsAwarded())
                    .correct(ans.getCorrect())
                    .explanation(ans.getQuestion().getExplanation())
                    .build()).collect(Collectors.toList());
        }

        // FIX: include passScorePercent and identityNameGiven in the DTO
        return QuizAttemptDTO.builder()
                .id(a.getId()).quizId(a.getQuiz().getId()).quizTitle(a.getQuiz().getTitle())
                .passScorePercent(a.getQuiz().getPassScorePercent())
                .userId(a.getUser().getId()).userName(a.getUser().getFullName())
                .status(a.getStatus()).attemptNumber(a.getAttemptNumber())
                .startedAt(a.getStartedAt()).submittedAt(a.getSubmittedAt()).deadlineAt(a.getDeadlineAt())
                .rawScore(a.getRawScore()).maxScore(a.getMaxScore())
                .scorePercent(a.getScorePercent()).passed(a.getPassed())
                .resultHash(a.getResultHash()).hashValid(a.isHashValid())
                .identityConfirmed(a.isIdentityConfirmed())
                .identityNameGiven(a.getIdentityNameGiven())
                .hasIncident(a.isHasIncident())
                .incidentCount(a.getIncidents().size())
                .reviewNotes(a.getReviewNotes()).reviewedBy(a.getReviewedBy())
                .invalidatedAt(a.getInvalidatedAt()).invalidatedBy(a.getInvalidatedBy())
                .invalidationReason(a.getInvalidationReason())
                .questions(qs).answers(answers)
                .build();
    }

    private ProctoringIncidentDTO toIncidentDTO(ProctoringIncident i) {
        return ProctoringIncidentDTO.builder()
                .id(i.getId()).attemptId(i.getAttempt().getId())
                .userId(i.getAttempt().getUser().getId())
                .userName(i.getAttempt().getUser().getFullName())
                .quizTitle(i.getAttempt().getQuiz().getTitle())
                .incidentType(i.getIncidentType()).description(i.getDescription())
                .occurredAt(i.getOccurredAt()).autoDetected(i.isAutoDetected())
                .resolved(i.isResolved()).resolvedAt(i.getResolvedAt())
                .resolvedBy(i.getResolvedBy()).resolutionNotes(i.getResolutionNotes())
                .severity(i.getSeverity())
                .build();
    }
}

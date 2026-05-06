package com.elco.dto.assessment;

import com.elco.entity.enums.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

public class AssessmentDTOs {

    // ── Quiz management ───────────────────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class QuizDTO {
        private Long id;
        private Long courseId;
        private String courseTitle;
        private String title;
        private String description;
        private int timeLimitMinutes;
        private int questionsPerAttempt;
        private int passScorePercent;
        private int maxAttempts;
        private boolean randomiseOptions;
        private boolean grantsCertification;
        private boolean proctoringEnabled;
        private boolean active;
        private int totalQuestionsInBank;
        private LocalDateTime createdAt;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CreateQuizRequest {
        private Long courseId;
        private String title;
        private String description;
        private int timeLimitMinutes;
        private int questionsPerAttempt;
        private int passScorePercent;
        private int maxAttempts;
        private boolean randomiseOptions;
        private boolean grantsCertification;
        private boolean proctoringEnabled;
    }

    // ── Question management ───────────────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class QuestionDTO {
        private Long id;
        private Long quizId;
        private QuestionType questionType;
        private String stem;
        private String bankTag;
        private int points;
        private String explanation;
        private boolean active;
        private List<AnswerOptionDTO> options;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AnswerOptionDTO {
        private Long id;
        private String optionText;
        private boolean correct;   // only visible to authors, hidden in learner delivery
        private int displayOrder;
    }

    /** Learner-facing option — no correct flag exposed. */
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class DeliveredOptionDTO {
        private Long id;
        private String optionText;
        private int displayOrder;
    }

    /** Learner-facing question — no correct answers exposed, options already shuffled. */
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class DeliveredQuestionDTO {
        private Long id;
        private QuestionType questionType;
        private String stem;
        private int points;
        private List<DeliveredOptionDTO> options;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CreateQuestionRequest {
        private QuestionType questionType;
        private String stem;
        private String bankTag;
        private int points;
        private String explanation;
        private List<CreateAnswerOptionRequest> options;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CreateAnswerOptionRequest {
        private String optionText;
        private boolean correct;
        private int displayOrder;
    }

    // ── Attempt lifecycle ─────────────────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class QuizAttemptDTO {
        private Long id;
        private Long quizId;
        private String quizTitle;
        /** FIX: expose passScorePercent so frontend ScoreBar knows the pass threshold. */
        private int passScorePercent;
        private Long userId;
        private String userName;
        private AttemptStatus status;
        private int attemptNumber;
        private LocalDateTime startedAt;
        private LocalDateTime submittedAt;
        private LocalDateTime deadlineAt;
        private Integer rawScore;
        private Integer maxScore;
        private Double scorePercent;
        private Boolean passed;
        private String resultHash;
        private boolean hashValid;
        private boolean identityConfirmed;
        /** FIX: expose the name the learner submitted for identity check. */
        private String identityNameGiven;
        private boolean hasIncident;
        private int incidentCount;
        private String reviewNotes;
        private String reviewedBy;
        private LocalDateTime invalidatedAt;
        private String invalidatedBy;
        private String invalidationReason;
        private List<DeliveredQuestionDTO> questions; // populated only when status=IN_PROGRESS
        private List<AttemptAnswerDTO> answers;       // populated only after grading
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AttemptAnswerDTO {
        private Long questionId;
        private String questionStem;
        private String selectedOptionIds;
        private String textAnswer;
        private Integer pointsAwarded;
        private Boolean correct;
        private String explanation;
    }

    /** Learner submits their answers. */
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class SubmitAttemptRequest {
        private List<AnswerSubmission> answers;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AnswerSubmission {
        private Long questionId;
        private String selectedOptionIds;
        private String textAnswer;
    }

    /** US06 AC2: Identity confirmation before starting a proctored quiz. */
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class IdentityConfirmRequest {
        private String fullName;
        private String declaration;
    }

    // ── Proctoring incidents ──────────────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ProctoringIncidentDTO {
        private Long id;
        private Long attemptId;
        private Long userId;
        private String userName;
        private String quizTitle;
        private IncidentType incidentType;
        private String description;
        private LocalDateTime occurredAt;
        private boolean autoDetected;
        private boolean resolved;
        private LocalDateTime resolvedAt;
        private String resolvedBy;
        private String resolutionNotes;
        private String severity;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class FlagIncidentRequest {
        private Long attemptId;
        private IncidentType incidentType;
        private String description;
        private String severity;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ResolveIncidentRequest {
        private String resolutionNotes;
    }

    // ── Admin result management ───────────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class InvalidateAttemptRequest {
        private String reason;
    }

    // ── Summary ───────────────────────────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AssessmentSummaryDTO {
        private int totalQuizzes;
        private int totalAttempts;
        private int gradedAttempts;
        private int flaggedAttempts;
        private int invalidatedAttempts;
        private long openIncidents;
        private double avgScorePercent;
        private double avgPassRate;
    }
}

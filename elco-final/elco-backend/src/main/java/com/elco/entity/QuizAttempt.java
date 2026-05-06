package com.elco.entity;

import com.elco.entity.enums.AttemptStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * US06 AC3: Tamper-evident assessment result.
 *
 * Once status = SUBMITTED or GRADED, the score fields and resultHash
 * are frozen. Any later modification by an admin is recorded in the
 * audit trail and requires an explicit invalidation action.
 *
 * resultHash is a SHA-256 of:
 *   attemptId | userId | quizId | rawScore | maxScore | submittedAt
 * — so any post-submission score change breaks the hash, giving a
 *   tamper-evident audit trail.
 */
@Entity
@Table(name = "quiz_attempts", indexes = {
    @Index(name = "idx_attempt_user",  columnList = "user_id"),
    @Index(name = "idx_attempt_quiz",  columnList = "quiz_id"),
    @Index(name = "idx_attempt_status",columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
public class QuizAttempt extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id", nullable = false)
    private Quiz quiz;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AttemptStatus status = AttemptStatus.NOT_STARTED;

    /** Attempt number for this user on this quiz (1-based). */
    @Column(name = "attempt_number")
    private int attemptNumber = 1;

    /** Randomly-ordered list of question IDs served in this attempt (JSON array). */
    @Column(name = "question_sequence", length = 2000)
    private String questionSequence;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    /** Deadline derived from startedAt + quiz.timeLimitMinutes. */
    @Column(name = "deadline_at")
    private LocalDateTime deadlineAt;

    // ── US06 AC3: locked result fields ───────────────────────────────────────
    @Column(name = "raw_score")
    private Integer rawScore;

    @Column(name = "max_score")
    private Integer maxScore;

    @Column(name = "score_percent")
    private Double scorePercent;

    @Column(name = "passed")
    private Boolean passed;

    /**
     * SHA-256 of "attemptId|userId|quizId|rawScore|maxScore|submittedAt".
     * Computed at submission and stored — any tampering breaks this value.
     */
    @Column(name = "result_hash", length = 64)
    private String resultHash;

    /** True if resultHash still matches re-computed value (verified at read-time). */
    @Transient
    private boolean hashValid;

    // ── US06 AC2: proctoring / identity ──────────────────────────────────────
    /** Learner confirmed their identity before starting. */
    @Column(name = "identity_confirmed")
    private boolean identityConfirmed = false;

    @Column(name = "identity_confirmed_at")
    private LocalDateTime identityConfirmedAt;

    @Column(name = "identity_name_given", length = 200)
    private String identityNameGiven;

    /** True when at least one proctoring incident has been raised. */
    @Column(name = "has_incident")
    private boolean hasIncident = false;

    /** Admin / compliance notes added after review. */
    @Column(name = "review_notes", length = 1000)
    private String reviewNotes;

    @Column(name = "reviewed_by", length = 100)
    private String reviewedBy;

    @Column(name = "invalidated_at")
    private LocalDateTime invalidatedAt;

    @Column(name = "invalidated_by", length = 100)
    private String invalidatedBy;

    @Column(name = "invalidation_reason", length = 500)
    private String invalidationReason;

    @OneToMany(mappedBy = "attempt", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AttemptAnswer> answers = new ArrayList<>();

    @OneToMany(mappedBy = "attempt", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("occurredAt ASC")
    private List<ProctoringIncident> incidents = new ArrayList<>();
}

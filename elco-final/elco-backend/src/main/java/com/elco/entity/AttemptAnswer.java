package com.elco.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Records the learner's chosen answer(s) for one question in an attempt.
 * For MULTIPLE_CHOICE / TRUE_FALSE: selectedOptionIds is a single ID.
 * For MULTI_SELECT: selectedOptionIds is a comma-separated list of IDs.
 * For SHORT_ANSWER: textAnswer holds the free-text response.
 */
@Entity
@Table(name = "attempt_answers", indexes = {
    @Index(name = "idx_answer_attempt", columnList = "attempt_id"),
    @Index(name = "idx_answer_question", columnList = "question_id")
})
@Getter
@Setter
@NoArgsConstructor
public class AttemptAnswer extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attempt_id", nullable = false)
    private QuizAttempt attempt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    /** Comma-separated selected option IDs (null for SHORT_ANSWER). */
    @Column(name = "selected_option_ids", length = 500)
    private String selectedOptionIds;

    /** Free-text answer for SHORT_ANSWER questions. */
    @Column(name = "text_answer", length = 2000)
    private String textAnswer;

    @Column(name = "points_awarded")
    private Integer pointsAwarded;

    @Column(name = "is_correct")
    private Boolean correct;
}

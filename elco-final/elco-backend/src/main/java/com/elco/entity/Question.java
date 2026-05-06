package com.elco.entity;

import com.elco.entity.enums.QuestionType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * US06 AC1: A single item in a quiz's question bank.
 * Questions are randomly selected per-attempt based on Quiz.questionsPerAttempt.
 */
@Entity
@Table(name = "questions", indexes = {
    @Index(name = "idx_question_quiz", columnList = "quiz_id"),
    @Index(name = "idx_question_bank_tag", columnList = "bank_tag")
})
@Getter
@Setter
@NoArgsConstructor
public class Question extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id", nullable = false)
    private Quiz quiz;

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type", nullable = false, length = 20)
    private QuestionType questionType = QuestionType.MULTIPLE_CHOICE;

    @Column(name = "stem", nullable = false, length = 2000)
    private String stem;

    /** Optional grouping tag — used for stratified random sampling. */
    @Column(name = "bank_tag", length = 100)
    private String bankTag;

    /** Points this question is worth. */
    @Column(name = "points", nullable = false)
    private int points = 1;

    @Column(name = "explanation", length = 1000)
    private String explanation;

    @Column(name = "active")
    private boolean active = true;

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder ASC")
    private List<AnswerOption> options = new ArrayList<>();
}

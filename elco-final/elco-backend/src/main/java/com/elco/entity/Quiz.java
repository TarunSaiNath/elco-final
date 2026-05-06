package com.elco.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * US06 AC1: A quiz belongs to one Course and contains a bank of questions.
 * When a learner starts an attempt, `questionsPerAttempt` questions are
 * drawn at random from the bank (randomised question banks).
 */
@Entity
@Table(name = "quizzes")
@Getter
@Setter
@NoArgsConstructor
public class Quiz extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", length = 1000)
    private String description;

    /** Minutes allowed per attempt. 0 = no limit. */
    @Column(name = "time_limit_minutes")
    private int timeLimitMinutes = 0;

    /** How many questions to randomly draw from the bank per attempt. */
    @Column(name = "questions_per_attempt", nullable = false)
    private int questionsPerAttempt = 10;

    /** Pass mark as a percentage 0–100. */
    @Column(name = "pass_score_percent", nullable = false)
    private int passScorePercent = 70;

    /** Max number of attempts a learner may take. 0 = unlimited. */
    @Column(name = "max_attempts")
    private int maxAttempts = 1;

    /** Randomise answer-option order within each question. */
    @Column(name = "randomise_options")
    private boolean randomiseOptions = true;

    /** Whether this quiz grants a certification on pass. */
    @Column(name = "grants_certification")
    private boolean grantsCertification = false;

    /** Proctoring enabled — triggers identity check + incident monitoring. */
    @Column(name = "proctoring_enabled")
    private boolean proctoringEnabled = false;

    @Column(name = "active")
    private boolean active = true;

    @OneToMany(mappedBy = "quiz", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Question> questions = new ArrayList<>();
}

package com.elco.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "session_surveys")
@Getter
@Setter
@NoArgsConstructor
public class SessionSurvey extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private CourseSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User respondent;

    /** 1–5 overall satisfaction */
    @Column(name = "overall_rating", nullable = false)
    private int overallRating;

    /** 1–5 content quality */
    @Column(name = "content_rating")
    private Integer contentRating;

    /** 1–5 instructor rating */
    @Column(name = "instructor_rating")
    private Integer instructorRating;

    /** 1–5 pace */
    @Column(name = "pace_rating")
    private Integer paceRating;

    @Column(name = "would_recommend")
    private Boolean wouldRecommend;

    @Column(name = "open_feedback", length = 2000)
    private String openFeedback;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "survey_token", length = 100, unique = true)
    private String surveyToken;
}

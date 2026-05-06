package com.elco.dto.kpi;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * US14 AC3: ROI view combining course costs with business KPIs.
 * Per-course breakdown of investment vs measurable learning outcomes.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseRoiDTO {

    private Long courseId;
    private String courseTitle;
    private String category;

    // ── Cost side ────────────────────────────────────────────────────────────
    /** Total training spend on this course (all sessions, all learners). */
    private BigDecimal totalCost;

    /** Cost per enrolled learner. */
    private BigDecimal costPerLearner;

    /** Cost per learner who actually completed the course. */
    private BigDecimal costPerCompletion;

    // ── Business KPI side ─────────────────────────────────────────────────────
    private long enrollmentCount;
    private long completionCount;

    /** Completion rate 0–100. */
    private double completionRate;

    /** How many certifications were issued after this course. */
    private long certificationCount;

    /** Certification conversion rate: certifications / completions * 100. */
    private double certificationRate;

    /** Average score of learners who completed. */
    private double avgCompletionScore;

    /** Average survey rating (1–5) if surveys exist. */
    private Double avgSurveyRating;

    // ── ROI calculation ────────────────────────────────────────────────────────
    /**
     * ROI Index — a composite score 0–100 combining:
     *   40% weight → completion rate
     *   30% weight → certification rate
     *   20% weight → survey satisfaction (if available)
     *   10% weight → avg completion score normalised to 100
     *
     * Higher = better return on training investment.
     */
    private double roiIndex;

    /**
     * Qualitative ROI tier based on roiIndex:
     *   EXCELLENT ≥ 75 | GOOD 50–74 | FAIR 25–49 | POOR < 25
     */
    private String roiTier;

    /**
     * Estimated value generated: completions × avg score × a fixed productivity
     * multiplier ($50 per completion point, configurable).
     * completions * avgScore * $50 / 100
     */
    private BigDecimal estimatedValueGenerated;

    /**
     * Simple ROI %: (estimatedValueGenerated - totalCost) / totalCost * 100.
     * Negative means the course costs more than measured value produced.
     */
    private double roiPercent;
}

package com.elco.dto.kpi;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * US14 AC3: Portfolio-level ROI summary — total investment vs total KPI output.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoiSummaryDTO {

    private int year;

    // ── Total investment ──────────────────────────────────────────────────────
    private BigDecimal totalTrainingCost;
    private BigDecimal avgCostPerLearner;
    private BigDecimal avgCostPerCompletion;

    // ── Portfolio KPIs ────────────────────────────────────────────────────────
    private long totalLearners;
    private long totalEnrollments;
    private long totalCompletions;
    private long totalCertifications;
    private double overallCompletionRate;
    private double overallCertificationRate;
    private double avgRoiIndex;

    /** Total estimated value generated across all courses. */
    private BigDecimal totalEstimatedValue;

    /** Portfolio-level ROI %: (totalValue - totalCost) / totalCost * 100 */
    private double portfolioRoiPercent;

    // ── Breakdowns ────────────────────────────────────────────────────────────
    /** ROI by department: dept → roi%. */
    private Map<String, Double> roiByDepartment;

    /** Cost by department: dept → total cost. */
    private Map<String, BigDecimal> costByDepartment;

    /** Completion rate by department. */
    private Map<String, Double> completionRateByDepartment;

    /** ROI by course category: category → roi%. */
    private Map<String, Double> roiByCategory;

    /** Monthly spend trend: "YYYY-MM" → cost. */
    private Map<String, BigDecimal> monthlySpend;

    // ── Per-course detail ─────────────────────────────────────────────────────
    /** All courses sorted by roiIndex descending. */
    private List<CourseRoiDTO> courseBreakdown;

    /** Top 5 courses by ROI index. */
    private List<CourseRoiDTO> topRoiCourses;

    /** Bottom 5 courses by ROI index (need improvement). */
    private List<CourseRoiDTO> lowestRoiCourses;
}

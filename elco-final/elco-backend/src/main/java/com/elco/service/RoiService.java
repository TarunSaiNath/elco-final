package com.elco.service;

import com.elco.dto.kpi.CourseRoiDTO;
import com.elco.dto.kpi.RoiSummaryDTO;
import com.elco.entity.Course;
import com.elco.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

import java.util.*;
import java.util.stream.Collectors;

/**
 * US14 AC3: ROI view combining course costs with business KPIs.
 *
 * ROI Index (0–100) formula:
 *   40% × completion rate
 *   30% × certification conversion rate
 *   20% × satisfaction score (survey avg / 5 × 100, or 50 if no data)
 *   10% × avg completion score (normalised 0–100)
 *
 * Estimated Value = completions × avgScore × $50 multiplier
 * ROI % = (estimatedValue - totalCost) / totalCost × 100
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoiService {

    /** Productivity value per completion point — tunable business parameter. */
    private static final BigDecimal VALUE_PER_COMPLETION_POINT = new BigDecimal("50");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final CourseRepository courseRepository;
    private final CostAttributionRepository costRepo;
    private final EnrollmentRepository enrollmentRepo;
    private final CertificationRepository certificationRepo;

    // ── Public API ────────────────────────────────────────────────────────────

    /** Full portfolio ROI for a given year (defaults to current year). */
    public RoiSummaryDTO getRoiSummary(int year) {
        List<CourseRoiDTO> courseRois = buildCourseRois(year);
        return buildSummary(year, courseRois);
    }

    /** Single-course ROI detail. */
    public CourseRoiDTO getCourseRoi(Long courseId, int year) {
        Map<Long, BigDecimal> costByCourse = loadCostByCourse(year);
        Map<Long, long[]> statsByCourse = loadEnrollmentStats();
        Map<Long, Long> certsByCourse = loadCertsByCourse();

        Course course = courseRepository.findById(courseId).orElse(null);
        if (course == null) return null;

        return buildCourseRoi(course, costByCourse, statsByCourse, certsByCourse);
    }

    // ── Core calculation ──────────────────────────────────────────────────────

    private List<CourseRoiDTO> buildCourseRois(int year) {
        Map<Long, BigDecimal> costByCourse = loadCostByCourse(year);
        Map<Long, long[]> statsByCourse = loadEnrollmentStats();   // [enrolled, completed, avgScore*100]
        Map<Long, Long> certsByCourse = loadCertsByCourse();

        // Only build ROI for courses that have at least some cost or enrollment data
        Set<Long> relevantCourseIds = new HashSet<>();
        relevantCourseIds.addAll(costByCourse.keySet());
        relevantCourseIds.addAll(statsByCourse.keySet());

        if (relevantCourseIds.isEmpty()) {
            // No data at all — build ROI for all published courses
            courseRepository.findAll().forEach(c -> relevantCourseIds.add(c.getId()));
        }

        List<CourseRoiDTO> results = new ArrayList<>();
        for (Long courseId : relevantCourseIds) {
            courseRepository.findById(courseId).ifPresent(course ->
                results.add(buildCourseRoi(course, costByCourse, statsByCourse, certsByCourse))
            );
        }

        results.sort(Comparator.comparingDouble(CourseRoiDTO::getRoiIndex).reversed());
        return results;
    }

    private CourseRoiDTO buildCourseRoi(
            Course course,
            Map<Long, BigDecimal> costByCourse,
            Map<Long, long[]> statsByCourse,
            Map<Long, Long> certsByCourse) {

        Long courseId = course.getId();

        BigDecimal totalCost = costByCourse.getOrDefault(courseId, BigDecimal.ZERO);

        long[] stats = statsByCourse.getOrDefault(courseId, new long[]{0L, 0L, 0L});
        long enrolled  = stats[0];
        long completed = stats[1];
        // avgScore is stored as score*100 (long) to avoid floating point in map, convert back
        double avgScore = stats[2] > 0 ? (stats[2] / 100.0) : 0.0;

        long certs = certsByCourse.getOrDefault(courseId, 0L);

        double completionRate     = enrolled == 0  ? 0.0 : (completed * 100.0) / enrolled;
        double certificationRate  = completed == 0 ? 0.0 : (certs * 100.0) / completed;

        BigDecimal costPerLearner    = enrolled == 0  ? BigDecimal.ZERO
                : totalCost.divide(BigDecimal.valueOf(enrolled), 2, RoundingMode.HALF_UP);
        BigDecimal costPerCompletion = completed == 0 ? BigDecimal.ZERO
                : totalCost.divide(BigDecimal.valueOf(completed), 2, RoundingMode.HALF_UP);

        // ROI index (0-100 composite)
        double satisfactionScore = 50.0; // neutral default when no survey data
        double roiIndex = computeRoiIndex(completionRate, certificationRate, satisfactionScore, avgScore);
        String roiTier  = roiTier(roiIndex);

        // Estimated value generated
        BigDecimal estimatedValue = BigDecimal.ZERO;
        if (completed > 0 && avgScore > 0) {
            estimatedValue = BigDecimal.valueOf(completed)
                    .multiply(BigDecimal.valueOf(avgScore))
                    .multiply(VALUE_PER_COMPLETION_POINT)
                    .divide(HUNDRED, 2, RoundingMode.HALF_UP);
        }

        // Simple ROI %
        double roiPercent = 0.0;
        if (totalCost.compareTo(BigDecimal.ZERO) > 0) {
            roiPercent = estimatedValue.subtract(totalCost)
                    .divide(totalCost, 4, RoundingMode.HALF_UP)
                    .multiply(HUNDRED)
                    .doubleValue();
        }

        return CourseRoiDTO.builder()
                .courseId(courseId)
                .courseTitle(course.getTitle())
                .category(course.getCategory())
                .totalCost(totalCost)
                .costPerLearner(costPerLearner)
                .costPerCompletion(costPerCompletion)
                .enrollmentCount(enrolled)
                .completionCount(completed)
                .completionRate(round1(completionRate))
                .certificationCount(certs)
                .certificationRate(round1(certificationRate))
                .avgCompletionScore(round1(avgScore))
                .avgSurveyRating(null) // survey data hook — populated when survey data available
                .roiIndex(round1(roiIndex))
                .roiTier(roiTier)
                .estimatedValueGenerated(estimatedValue)
                .roiPercent(round1(roiPercent))
                .build();
    }

    private RoiSummaryDTO buildSummary(int year, List<CourseRoiDTO> courseRois) {
        // Totals
        BigDecimal totalCost = costRepo.sumCostByYear(year);
        if (totalCost == null) totalCost = BigDecimal.ZERO;

        long totalLearners     = enrollmentRepo.count();
        long totalEnrollments  = enrollmentRepo.count();
        long totalCompletions  = courseRois.stream().mapToLong(CourseRoiDTO::getCompletionCount).sum();
        long totalCerts        = courseRois.stream().mapToLong(CourseRoiDTO::getCertificationCount).sum();

        double overallCompletion = totalEnrollments == 0 ? 0.0
                : (totalCompletions * 100.0) / totalEnrollments;
        double overallCert = totalCompletions == 0 ? 0.0
                : (totalCerts * 100.0) / totalCompletions;
        double avgRoiIndex = courseRois.stream()
                .mapToDouble(CourseRoiDTO::getRoiIndex).average().orElse(0.0);

        BigDecimal totalValue = courseRois.stream()
                .map(CourseRoiDTO::getEstimatedValueGenerated)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        double portfolioRoi = 0.0;
        if (totalCost.compareTo(BigDecimal.ZERO) > 0) {
            portfolioRoi = totalValue.subtract(totalCost)
                    .divide(totalCost, 4, RoundingMode.HALF_UP)
                    .multiply(HUNDRED)
                    .doubleValue();
        }

        BigDecimal avgCostPerLearner = totalLearners == 0 ? BigDecimal.ZERO
                : totalCost.divide(BigDecimal.valueOf(totalLearners), 2, RoundingMode.HALF_UP);
        BigDecimal avgCostPerCompletion = totalCompletions == 0 ? BigDecimal.ZERO
                : totalCost.divide(BigDecimal.valueOf(totalCompletions), 2, RoundingMode.HALF_UP);

        // Department-level breakdowns
        Map<String, BigDecimal> costByDept = buildCostByDept(year);
        Map<String, Double>     roiByDept  = buildRoiByDept(year, costByDept);
        Map<String, Double>     compByDept = buildCompletionRateByDept();
        Map<String, Double>     roiByCat   = buildRoiByCategory(courseRois);
        Map<String, BigDecimal> monthlySpend = buildMonthlySpend(year);

        // Top / bottom performers
        List<CourseRoiDTO> top5 = courseRois.stream()
                .filter(c -> c.getEnrollmentCount() > 0)
                .limit(5)
                .collect(Collectors.toList());
        List<CourseRoiDTO> bottom5 = courseRois.stream()
                .filter(c -> c.getEnrollmentCount() > 0)
                .sorted(Comparator.comparingDouble(CourseRoiDTO::getRoiIndex))
                .limit(5)
                .collect(Collectors.toList());

        return RoiSummaryDTO.builder()
                .year(year)
                .totalTrainingCost(totalCost)
                .avgCostPerLearner(avgCostPerLearner)
                .avgCostPerCompletion(avgCostPerCompletion)
                .totalLearners(totalLearners)
                .totalEnrollments(totalEnrollments)
                .totalCompletions(totalCompletions)
                .totalCertifications(totalCerts)
                .overallCompletionRate(round1(overallCompletion))
                .overallCertificationRate(round1(overallCert))
                .avgRoiIndex(round1(avgRoiIndex))
                .totalEstimatedValue(totalValue)
                .portfolioRoiPercent(round1(portfolioRoi))
                .costByDepartment(costByDept)
                .roiByDepartment(roiByDept)
                .completionRateByDepartment(compByDept)
                .roiByCategory(roiByCat)
                .monthlySpend(monthlySpend)
                .courseBreakdown(courseRois)
                .topRoiCourses(top5)
                .lowestRoiCourses(bottom5)
                .build();
    }

    // ── Data loaders ──────────────────────────────────────────────────────────

    private Map<Long, BigDecimal> loadCostByCourse(int year) {
        Map<Long, BigDecimal> map = new HashMap<>();
        for (Object[] row : costRepo.findCostByCourseForYear(year)) {
            if (row[0] != null) map.put((Long) row[0], (BigDecimal) row[1]);
        }
        return map;
    }

    /** Returns [enrolled, completed, avgScore*100] per courseId. */
    private Map<Long, long[]> loadEnrollmentStats() {
        Map<Long, long[]> map = new HashMap<>();
        for (Object[] row : enrollmentRepo.findEnrollmentStatsByCourse()) {
            Long courseId  = (Long) row[0];
            long enrolled  = ((Number) row[1]).longValue();
            long completed = ((Number) row[2]).longValue();
            // avgScore comes as Double or null
            double avgScore = row[3] != null ? ((Number) row[3]).doubleValue() : 0.0;
            map.put(courseId, new long[]{enrolled, completed, (long)(avgScore * 100)});
        }
        return map;
    }

    private Map<Long, Long> loadCertsByCourse() {
        Map<Long, Long> map = new HashMap<>();
        certificationRepo.findAll().forEach(c ->
            map.merge(c.getCourse().getId(), 1L, Long::sum)
        );
        return map;
    }

    private Map<String, BigDecimal> buildCostByDept(int year) {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        for (Object[] row : costRepo.findCostByDepartmentForYear(year)) {
            if (row[0] != null) map.put((String) row[0], (BigDecimal) row[1]);
        }
        return map;
    }

    private Map<String, Double> buildRoiByDept(int year, Map<String, BigDecimal> costByDept) {
        // dept ROI: for each dept, get completions and avg score, estimate value
        Map<String, long[]> deptStats = new HashMap<>();
        for (Object[] row : enrollmentRepo.findEnrollmentStatsByDepartment()) {
            String dept = (String) row[0];
            if (dept == null) continue;
            long enrolled  = ((Number) row[1]).longValue();
            long completed = ((Number) row[2]).longValue();
            deptStats.put(dept, new long[]{enrolled, completed});
        }

        Map<String, Double> roiByDept = new LinkedHashMap<>();
        for (Map.Entry<String, BigDecimal> e : costByDept.entrySet()) {
            String dept = e.getKey();
            BigDecimal cost = e.getValue();
            long[] stats = deptStats.getOrDefault(dept, new long[]{0, 0});
            long completed = stats[1];
            // Use 75 as avg score placeholder when no per-dept score available
            BigDecimal value = cost.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO
                    : BigDecimal.valueOf(completed).multiply(new BigDecimal("75"))
                        .multiply(VALUE_PER_COMPLETION_POINT)
                        .divide(HUNDRED, 2, RoundingMode.HALF_UP);
            double roi = cost.compareTo(BigDecimal.ZERO) > 0
                    ? value.subtract(cost).divide(cost, 4, RoundingMode.HALF_UP)
                            .multiply(HUNDRED).doubleValue()
                    : 0.0;
            roiByDept.put(dept, round1(roi));
        }
        return roiByDept;
    }

    private Map<String, Double> buildCompletionRateByDept() {
        Map<String, Double> map = new LinkedHashMap<>();
        for (Object[] row : enrollmentRepo.findEnrollmentStatsByDepartment()) {
            String dept = (String) row[0];
            if (dept == null) continue;
            long enrolled  = ((Number) row[1]).longValue();
            long completed = ((Number) row[2]).longValue();
            double rate = enrolled == 0 ? 0.0 : (completed * 100.0) / enrolled;
            map.put(dept, round1(rate));
        }
        return map;
    }

    private Map<String, Double> buildRoiByCategory(List<CourseRoiDTO> courseRois) {
        Map<String, List<Double>> byCategory = new LinkedHashMap<>();
        for (CourseRoiDTO c : courseRois) {
            if (c.getCategory() != null) {
                byCategory.computeIfAbsent(c.getCategory(), k -> new ArrayList<>()).add(c.getRoiIndex());
            }
        }
        Map<String, Double> result = new LinkedHashMap<>();
        byCategory.forEach((cat, vals) ->
            result.put(cat, round1(vals.stream().mapToDouble(d -> d).average().orElse(0)))
        );
        return result;
    }

    private Map<String, BigDecimal> buildMonthlySpend(int year) {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        for (Object[] row : costRepo.findMonthlySpendForYear(year)) {
            int month = ((Number) row[0]).intValue();
            BigDecimal spend = (BigDecimal) row[1];
            String label = year + "-" + String.format("%02d", month);
            map.put(label, spend);
        }
        return map;
    }

    // ── ROI formula helpers ───────────────────────────────────────────────────

    private double computeRoiIndex(double completionRate, double certRate,
                                    double satisfactionPct, double avgScore) {
        double scoreNorm = Math.min(avgScore, 100.0);
        return  (0.40 * completionRate)
              + (0.30 * certRate)
              + (0.20 * satisfactionPct)
              + (0.10 * scoreNorm);
    }

    private String roiTier(double index) {
        if (index >= 75) return "EXCELLENT";
        if (index >= 50) return "GOOD";
        if (index >= 25) return "FAIR";
        return "POOR";
    }

    private double round1(double d) {
        return Math.round(d * 10.0) / 10.0;
    }
}

package com.elco.service;

import com.elco.dto.kpi.KpiTrendDTOs.*;
import com.elco.entity.LearningEvent;
import com.elco.entity.enums.EventType;
import com.elco.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.*;
import java.util.stream.Collectors;

/**
 * US13 AC1: Monthly time-series KPI trends with targets and variance.
 * US13 AC2: CSV export used by scheduler and direct download.
 *
 * NOTE: All date-bucketing is done in Java, not JPQL, to remain 100% H2-compatible.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class KpiTrendService {

    private final LearningEventRepository eventRepo;
    private final CostAttributionRepository costRepo;

    // Configurable monthly targets (sensible defaults — adjust per org)
    private static final double TARGET_ENROLLMENTS   = 20.0;
    private static final double TARGET_COMPLETIONS   = 15.0;
    private static final double TARGET_CERTS         = 5.0;
    private static final double TARGET_SPEND         = 5000.0;

    // ── US13 AC1: Trend endpoint ──────────────────────────────────────────────

    public KpiTrendDTO getTrend(int year) {
        if (year == 0) year = LocalDate.now().getYear();

        LocalDateTime yearStart = LocalDate.of(year, 1, 1).atStartOfDay();
        LocalDateTime yearEnd   = LocalDate.of(year, 12, 31).atTime(23, 59, 59);

        // Fetch raw events — one DB call each
        List<LearningEvent> rawEnrollments = eventRepo.findByTypeInRange(
                EventType.ENROLLED, yearStart, yearEnd);
        List<LearningEvent> rawCerts = eventRepo.findByTypeInRange(
                EventType.CERTIFICATION_ISSUED, yearStart, yearEnd);

        // Completion events from Enrollment.completedAt — reuse event COMPLETED type
        List<LearningEvent> rawCompletions = eventRepo.findByTypeInRange(
                EventType.COMPLETED, yearStart, yearEnd);

        // Build monthly buckets in Java
        int upToMonth = (year == LocalDate.now().getYear())
                ? LocalDate.now().getMonthValue() : 12;

        List<TimeSeriesPoint> enrollmentSeries    = bucketByMonth(rawEnrollments, year, upToMonth, TARGET_ENROLLMENTS);
        List<TimeSeriesPoint> completionSeries    = bucketByMonth(rawCompletions,  year, upToMonth, TARGET_COMPLETIONS);
        List<TimeSeriesPoint> certSeries          = bucketByMonth(rawCerts,        year, upToMonth, TARGET_CERTS);
        List<TimeSeriesPoint> spendSeries         = buildSpendSeries(year, upToMonth);

        // Segmentation
        Map<String, Double> byDept     = buildCompletionByDept(yearStart, yearEnd);
        Map<String, Long>   byCategory = buildEnrollByCategory(yearStart, yearEnd);
        Map<String, Double> byRole     = buildCompletionByRole(yearStart, yearEnd);

        // Year totals
        double totalE = enrollmentSeries.stream().mapToDouble(TimeSeriesPoint::getActual).sum();
        double totalC = completionSeries.stream().mapToDouble(TimeSeriesPoint::getActual).sum();
        double totalK = certSeries.stream().mapToDouble(TimeSeriesPoint::getActual).sum();
        BigDecimal totalSpend = spendSeries.stream()
                .map(p -> BigDecimal.valueOf(p.getActual()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        double avgComp = totalE == 0 ? 0.0 : round1(totalC / totalE * 100.0);

        return KpiTrendDTO.builder()
                .year(year)
                .enrollments(enrollmentSeries)
                .completions(completionSeries)
                .certifications(certSeries)
                .monthlySpend(spendSeries)
                .completionRateByDept(byDept)
                .enrollmentsByCategory(byCategory)
                .completionRateByRole(byRole)
                .yearTotalEnrollments(totalE)
                .yearTotalCompletions(totalC)
                .yearTotalCertifications(totalK)
                .yearTotalSpend(totalSpend)
                .avgCompletionRate(avgComp)
                .build();
    }

    // ── Series builders ──────────────────────────────────────────────────────

    /** Buckets a flat list of LearningEvents into 12 monthly TimeSeriesPoints. */
    private List<TimeSeriesPoint> bucketByMonth(List<LearningEvent> events,
                                                 int year, int upToMonth, double target) {
        // Count per month
        Map<Integer, Long> counts = new HashMap<>();
        for (LearningEvent e : events) {
            int month = e.getOccurredAt().getMonthValue();
            counts.merge(month, 1L, Long::sum);
        }

        List<TimeSeriesPoint> series = new ArrayList<>();
        for (int m = 1; m <= upToMonth; m++) {
            double actual   = counts.getOrDefault(m, 0L).doubleValue();
            double variance = round1(actual - target);
            double varPct   = target == 0 ? 0.0 : round1(variance / target * 100.0);
            series.add(TimeSeriesPoint.builder()
                    .period(year + "-" + String.format("%02d", m))
                    .label(monthLabel(m, year))
                    .actual(actual)
                    .target(target)
                    .variance(variance)
                    .variancePct(varPct)
                    .build());
        }
        return series;
    }

    private List<TimeSeriesPoint> buildSpendSeries(int year, int upToMonth) {
        // Load existing monthly spend data
        List<Object[]> rows = costRepo.findMonthlySpendForYear(year);
        Map<Integer, Double> byMonth = new HashMap<>();
        for (Object[] row : rows) {
            byMonth.put(((Number) row[0]).intValue(),
                    row[1] != null ? ((Number) row[1]).doubleValue() : 0.0);
        }

        List<TimeSeriesPoint> series = new ArrayList<>();
        for (int m = 1; m <= upToMonth; m++) {
            double actual   = byMonth.getOrDefault(m, 0.0);
            double variance = round1(actual - TARGET_SPEND);
            double varPct   = TARGET_SPEND == 0 ? 0.0 : round1(variance / TARGET_SPEND * 100.0);
            series.add(TimeSeriesPoint.builder()
                    .period(year + "-" + String.format("%02d", m))
                    .label(monthLabel(m, year))
                    .actual(round2(actual))
                    .target(TARGET_SPEND)
                    .variance(round2(variance))
                    .variancePct(varPct)
                    .build());
        }
        return series;
    }

    // ── Segmentation ─────────────────────────────────────────────────────────

    private Map<String, Double> buildCompletionByDept(LocalDateTime from, LocalDateTime to) {
        Map<String, Double> result = new LinkedHashMap<>();
        for (Object[] row : eventRepo.completionRateByDeptInRange(from, to)) {
            String dept   = (String) row[0];
            long enrolled = ((Number) row[1]).longValue();
            long completed= ((Number) row[2]).longValue();
            if (enrolled > 0) result.put(dept, round1(completed * 100.0 / enrolled));
        }
        return result;
    }

    private Map<String, Long> buildEnrollByCategory(LocalDateTime from, LocalDateTime to) {
        Map<String, Long> result = new LinkedHashMap<>();
        for (Object[] row : eventRepo.enrollmentsByCategoryInRange(from, to)) {
            result.put((String) row[0], ((Number) row[1]).longValue());
        }
        return result;
    }

    private Map<String, Double> buildCompletionByRole(LocalDateTime from, LocalDateTime to) {
        Map<String, Double> result = new LinkedHashMap<>();
        for (Object[] row : eventRepo.completionRateByRoleInRange(from, to)) {
            String role   = (String) row[0];
            long enrolled = ((Number) row[1]).longValue();
            long completed= ((Number) row[2]).longValue();
            if (enrolled > 0) result.put(role, round1(completed * 100.0 / enrolled));
        }
        return result;
    }

    // ── US13 AC2: CSV generation ──────────────────────────────────────────────

    public String generateCsvReport(int year) {
        if (year == 0) year = LocalDate.now().getYear();
        KpiTrendDTO t = getTrend(year);

        StringBuilder csv = new StringBuilder();
        csv.append("ELCO KPI Report,Year: ").append(year).append("\r\n");
        csv.append("Generated,").append(LocalDate.now()).append("\r\n\r\n");

        // Summary
        csv.append("=== ANNUAL SUMMARY ===\r\n");
        csv.append("Metric,Value\r\n");
        csv.append("Total Enrollments,").append((long) t.getYearTotalEnrollments()).append("\r\n");
        csv.append("Total Completions,").append((long) t.getYearTotalCompletions()).append("\r\n");
        csv.append("Total Certifications,").append((long) t.getYearTotalCertifications()).append("\r\n");
        csv.append("Total Training Spend,$").append(t.getYearTotalSpend()).append("\r\n");
        csv.append("Average Completion Rate,").append(t.getAvgCompletionRate()).append("%\r\n\r\n");

        // Monthly trend
        csv.append("=== MONTHLY TREND ===\r\n");
        csv.append("Month,Enrollments,Enrol Target,Enrol Variance,");
        csv.append("Completions,Comp Target,Comp Variance,");
        csv.append("Certifications,Cert Target,Cert Variance,");
        csv.append("Spend ($),Spend Target ($),Spend Variance ($)\r\n");

        int months = Math.max(t.getEnrollments().size(), t.getCompletions().size());
        for (int i = 0; i < months; i++) {
            TimeSeriesPoint e = get(t.getEnrollments(),   i);
            TimeSeriesPoint c = get(t.getCompletions(),   i);
            TimeSeriesPoint k = get(t.getCertifications(), i);
            TimeSeriesPoint s = get(t.getMonthlySpend(),  i);
            csv.append(e != null ? e.getLabel() : "").append(",");
            appendPoint(csv, e); csv.append(",");
            appendPoint(csv, c); csv.append(",");
            appendPoint(csv, k); csv.append(",");
            appendSpendPoint(csv, s);
            csv.append("\r\n");
        }
        csv.append("\r\n");

        // Segmentation by dept
        if (!t.getCompletionRateByDept().isEmpty()) {
            csv.append("=== COMPLETION RATE BY DEPARTMENT ===\r\n");
            csv.append("Department,Completion Rate (%)\r\n");
            t.getCompletionRateByDept().forEach((d, r) ->
                csv.append(esc(d)).append(",").append(r).append("\r\n"));
            csv.append("\r\n");
        }

        // Segmentation by category
        if (!t.getEnrollmentsByCategory().isEmpty()) {
            csv.append("=== ENROLLMENTS BY COURSE CATEGORY ===\r\n");
            csv.append("Category,Enrollment Count\r\n");
            t.getEnrollmentsByCategory().forEach((cat, cnt) ->
                csv.append(esc(cat)).append(",").append(cnt).append("\r\n"));
            csv.append("\r\n");
        }

        // Segmentation by role
        if (!t.getCompletionRateByRole().isEmpty()) {
            csv.append("=== COMPLETION RATE BY ROLE ===\r\n");
            csv.append("Role / Job Title,Completion Rate (%)\r\n");
            t.getCompletionRateByRole().forEach((r, v) ->
                csv.append(esc(r)).append(",").append(v).append("\r\n"));
        }

        return csv.toString();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void appendPoint(StringBuilder sb, TimeSeriesPoint p) {
        if (p == null) { sb.append("0,0,0"); return; }
        sb.append((long) p.getActual()).append(",")
          .append((long) p.getTarget()).append(",")
          .append((long) p.getVariance());
    }

    private void appendSpendPoint(StringBuilder sb, TimeSeriesPoint p) {
        if (p == null) { sb.append("0,0,0"); return; }
        sb.append(p.getActual()).append(",")
          .append(p.getTarget()).append(",")
          .append(p.getVariance());
    }

    private <T> T get(List<T> list, int i) {
        return (list != null && i < list.size()) ? list.get(i) : null;
    }

    private String monthLabel(int month, int year) {
        return java.time.Month.of(month)
                .getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + year;
    }

    private String esc(String v) {
        if (v == null) return "";
        return (v.contains(",") || v.contains("\"")) ? "\"" + v.replace("\"", "\"\"") + "\"" : v;
    }

    private double round1(double d) { return Math.round(d * 10.0)  / 10.0;  }
    private double round2(double d) { return Math.round(d * 100.0) / 100.0; }
}

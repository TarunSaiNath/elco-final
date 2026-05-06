package com.elco.dto.kpi;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class KpiTrendDTOs {

    /** One monthly data point: actual vs target vs variance */
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TimeSeriesPoint {
        private String period;        // "2025-01"
        private String label;         // "Jan 2025"
        private double actual;
        private double target;
        private double variance;      // actual - target
        private double variancePct;   // (actual-target)/target * 100
    }

    /** Full year trend across all KPI metrics + segmentation */
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class KpiTrendDTO {
        private int year;
        private List<TimeSeriesPoint> enrollments;
        private List<TimeSeriesPoint> completions;
        private List<TimeSeriesPoint> certifications;
        private List<TimeSeriesPoint> monthlySpend;

        // Segmentation breakdowns
        private Map<String, Double> completionRateByDept;
        private Map<String, Long>   enrollmentsByCategory;
        private Map<String, Double> completionRateByRole;

        // Year totals
        private double yearTotalEnrollments;
        private double yearTotalCompletions;
        private double yearTotalCertifications;
        private BigDecimal yearTotalSpend;
        private double avgCompletionRate;
    }

    /** Scheduled email report subscription */
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ScheduledReportConfigDTO {
        private Long   id;
        private String recipientEmail;
        private String recipientName;
        private String schedule;   // WEEKLY | MONTHLY
        private boolean active;
        private String createdBy;
        private String lastSentAt;
        private String nextSendAt;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CreateReportConfigRequest {
        private String recipientEmail;
        private String recipientName;
        private String schedule;   // WEEKLY | MONTHLY
    }
}

package com.elco.dto.kpi;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KpiDTO {

    private long totalUsers;
    private long totalCourses;
    private long totalSessions;
    private long totalEnrollments;
    private long totalCompletions;
    private long totalCertifications;

    private double enrollmentRate;
    private double completionRate;
    private double certificationRate;

    private long enrollmentsThisMonth;
    private long completionsThisMonth;
    private long certificationsThisMonth;

    private BigDecimal totalCostThisYear;
    private BigDecimal avgCostPerLearner;

    private long openSupportCases;

    private Map<String, Long> enrollmentsByCategory;
    private Map<String, BigDecimal> costByDepartment;
    private List<CourseKpiDTO> topCourses;
}

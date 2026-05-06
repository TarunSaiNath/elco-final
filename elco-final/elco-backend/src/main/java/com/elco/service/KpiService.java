package com.elco.service;

import com.elco.dto.kpi.CourseKpiDTO;
import com.elco.dto.kpi.KpiDTO;
import com.elco.entity.enums.CourseStatus;
import com.elco.entity.enums.EnrollmentStatus;
import com.elco.entity.enums.EventType;
import com.elco.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class KpiService {

    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final CourseSessionRepository sessionRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final CertificationRepository certificationRepository;
    private final LearningEventRepository learningEventRepository;
    private final SupportCaseRepository supportCaseRepository;
    private final CostAttributionRepository costAttributionRepository;

    public KpiDTO getKpis() {
        long totalUsers = userRepository.count();
        long totalCourses = courseRepository.count();
        long totalSessions = sessionRepository.count();
        long totalEnrollments = enrollmentRepository.count();

        long totalCompletions = enrollmentRepository.findAll().stream()
                .filter(e -> e.getStatus() == EnrollmentStatus.COMPLETED).count();
        long totalCertifications = certificationRepository.countActive();

        double completionRate = totalEnrollments == 0 ? 0.0
                : (totalCompletions * 100.0) / totalEnrollments;
        double enrollmentRate = totalUsers == 0 ? 0.0
                : (totalEnrollments * 100.0) / totalUsers;
        double certRate = totalUsers == 0 ? 0.0
                : (totalCertifications * 100.0) / totalUsers;

        LocalDateTime startOfMonth = LocalDate.now().withDayOfMonth(1).atStartOfDay();

        long enrollmentsMonth = learningEventRepository.countByTypeSince(
                EventType.ENROLLED, startOfMonth);
        long completionsMonth = enrollmentRepository.countCompletionsSince(startOfMonth);
        long certsMonth = learningEventRepository.countByTypeSince(
                EventType.CERTIFICATION_ISSUED, startOfMonth);

        int currentYear = LocalDate.now().getYear();
        BigDecimal totalCost = costAttributionRepository.sumCostByYear(currentYear);
        if (totalCost == null) totalCost = BigDecimal.ZERO;

        BigDecimal avgCost = totalUsers == 0 ? BigDecimal.ZERO
                : totalCost.divide(BigDecimal.valueOf(totalUsers), 2, RoundingMode.HALF_UP);

        long openCases = supportCaseRepository.countOpen();

        List<Object[]> deptCosts = costAttributionRepository.findCostByDepartmentForYear(currentYear);
        Map<String, BigDecimal> costByDept = new LinkedHashMap<>();
        for (Object[] row : deptCosts) {
            costByDept.put((String) row[0], (BigDecimal) row[1]);
        }

        List<CourseKpiDTO> topCourses = buildTopCourses();

        return KpiDTO.builder()
                .totalUsers(totalUsers)
                .totalCourses(totalCourses)
                .totalSessions(totalSessions)
                .totalEnrollments(totalEnrollments)
                .totalCompletions(totalCompletions)
                .totalCertifications(totalCertifications)
                .enrollmentRate(enrollmentRate)
                .completionRate(completionRate)
                .certificationRate(certRate)
                .enrollmentsThisMonth(enrollmentsMonth)
                .completionsThisMonth(completionsMonth)
                .certificationsThisMonth(certsMonth)
                .totalCostThisYear(totalCost)
                .avgCostPerLearner(avgCost)
                .openSupportCases(openCases)
                .costByDepartment(costByDept)
                .topCourses(topCourses)
                .build();
    }

    private List<CourseKpiDTO> buildTopCourses() {
        var enrollments = enrollmentRepository.findAll();
        Map<Long, Long> countByCourse = new HashMap<>();
        Map<Long, Long> completionsByCourse = new HashMap<>();
        Map<Long, String> titleByCourse = new HashMap<>();

        for (var e : enrollments) {
            Long courseId = e.getSession().getCourse().getId();
            titleByCourse.put(courseId, e.getSession().getCourse().getTitle());
            countByCourse.merge(courseId, 1L, Long::sum);
            if (e.getStatus() == EnrollmentStatus.COMPLETED) {
                completionsByCourse.merge(courseId, 1L, Long::sum);
            }
        }

        return countByCourse.entrySet().stream()
                .sorted(Map.Entry.<Long, Long>comparingByValue().reversed())
                .limit(10)
                .map(entry -> {
                    long enrolled = entry.getValue();
                    long completed = completionsByCourse.getOrDefault(entry.getKey(), 0L);
                    double rate = enrolled == 0 ? 0.0 : (completed * 100.0) / enrolled;
                    return CourseKpiDTO.builder()
                            .courseId(entry.getKey())
                            .courseTitle(titleByCourse.get(entry.getKey()))
                            .enrollmentCount(enrolled)
                            .completionCount(completed)
                            .completionRate(rate)
                            .build();
                })
                .collect(Collectors.toList());
    }
}

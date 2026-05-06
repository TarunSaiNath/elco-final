package com.elco.service;

import com.elco.entity.CostAttribution;
import com.elco.repository.CostAttributionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CostService {

    private final CostAttributionRepository costAttributionRepository;

    @Transactional
    public void recordCost(String department, Long courseId, Long sessionId,
                            Long userId, BigDecimal cost) {
        CostAttribution ca = new CostAttribution();
        ca.setDepartment(department);
        ca.setCourseId(courseId);
        ca.setSessionId(sessionId);
        ca.setUserId(userId);
        ca.setCost(cost);
        ca.setYear(LocalDate.now().getYear());
        ca.setMonth(LocalDate.now().getMonthValue());
        costAttributionRepository.save(ca);
    }

    public BigDecimal getTotalCostByDepartment(String department, int year) {
        BigDecimal total = costAttributionRepository.sumCostByDepartmentAndYear(department, year);
        return total != null ? total : BigDecimal.ZERO;
    }

    public List<CostAttribution> getDepartmentCosts(String department, int year, int month) {
        return costAttributionRepository.findByDepartmentAndYearAndMonth(department, year, month);
    }
}

package com.elco.repository;

import com.elco.entity.CostAttribution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface CostAttributionRepository extends JpaRepository<CostAttribution, Long> {

    List<CostAttribution> findByDepartmentAndYearAndMonth(String department, int year, int month);

    List<CostAttribution> findByDepartmentAndYear(String department, int year);

    @Query("SELECT SUM(c.cost) FROM CostAttribution c WHERE c.year = :year AND c.month = :month")
    BigDecimal sumCostByPeriod(@Param("year") int year, @Param("month") int month);

    @Query("SELECT SUM(c.cost) FROM CostAttribution c WHERE c.department = :dept AND c.year = :year")
    BigDecimal sumCostByDepartmentAndYear(@Param("dept") String department, @Param("year") int year);

    @Query("SELECT SUM(c.cost) FROM CostAttribution c WHERE c.year = :year")
    BigDecimal sumCostByYear(@Param("year") int year);

    @Query("""
        SELECT c.department, SUM(c.cost) FROM CostAttribution c
        WHERE c.year = :year
        GROUP BY c.department
        ORDER BY SUM(c.cost) DESC
        """)
    List<Object[]> findCostByDepartmentForYear(@Param("year") int year);

    // ── US14 AC3: ROI queries ─────────────────────────────────────────────────

    /** Total cost for a specific course across all sessions in a year. */
    @Query("SELECT COALESCE(SUM(c.cost), 0) FROM CostAttribution c WHERE c.courseId = :courseId AND c.year = :year")
    BigDecimal sumCostByCourseAndYear(@Param("courseId") Long courseId, @Param("year") int year);

    /** Cost grouped by course for a given year: [courseId, totalCost]. */
    @Query("""
        SELECT c.courseId, SUM(c.cost)
        FROM CostAttribution c
        WHERE c.year = :year AND c.courseId IS NOT NULL
        GROUP BY c.courseId
        """)
    List<Object[]> findCostByCourseForYear(@Param("year") int year);

    /** Monthly spend for a year: [month (int), totalCost]. */
    @Query("""
        SELECT c.month, SUM(c.cost)
        FROM CostAttribution c
        WHERE c.year = :year
        GROUP BY c.month
        ORDER BY c.month
        """)
    List<Object[]> findMonthlySpendForYear(@Param("year") int year);

    /** Cost by department for a specific course. */
    @Query("""
        SELECT c.department, SUM(c.cost)
        FROM CostAttribution c
        WHERE c.courseId = :courseId AND c.year = :year
        GROUP BY c.department
        """)
    List<Object[]> findCostByDeptForCourse(@Param("courseId") Long courseId, @Param("year") int year);

    /** All cost records for a given year — used for dept-level ROI. */
    @Query("SELECT c FROM CostAttribution c WHERE c.year = :year")
    List<CostAttribution> findByYear(@Param("year") int year);
}

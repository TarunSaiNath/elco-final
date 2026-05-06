package com.elco.repository;

import com.elco.entity.LearningEvent;
import com.elco.entity.enums.EventType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface LearningEventRepository extends JpaRepository<LearningEvent, Long> {

    Page<LearningEvent> findByUserId(Long userId, Pageable pageable);

    List<LearningEvent> findByUserIdAndEventType(Long userId, EventType eventType);

    @Query("""
        SELECT le FROM LearningEvent le
        WHERE le.occurredAt BETWEEN :from AND :to
        ORDER BY le.occurredAt DESC
        """)
    List<LearningEvent> findBetween(@Param("from") LocalDateTime from,
                                     @Param("to") LocalDateTime to);

    @Query("SELECT COUNT(le) FROM LearningEvent le " +
           "WHERE le.eventType = :type AND le.occurredAt >= :from")
    long countByTypeSince(@Param("type") EventType type,
                          @Param("from") LocalDateTime from);

    @Query("""
        SELECT COUNT(DISTINCT le.user.id) FROM LearningEvent le
        WHERE le.eventType = 'ENROLLED' AND le.occurredAt >= :from
        """)
    long countUniqueLearnersEnrolledSince(@Param("from") LocalDateTime from);

    // ── US13 AC1: Monthly time-series (H2-compatible — no YEAR()/MONTH()) ─────

    /**
     * Returns all events of a given type in a date range.
     * KpiTrendService buckets them by month in Java (avoids H2 date function issues).
     */
    @Query("SELECT le FROM LearningEvent le " +
           "WHERE le.eventType = :type " +
           "  AND le.occurredAt >= :from " +
           "  AND le.occurredAt < :to")
    List<LearningEvent> findByTypeInRange(
            @Param("type") EventType type,
            @Param("from") LocalDateTime from,
            @Param("to")   LocalDateTime to);

    // ── US13 AC1: Segmentation queries (also H2-compatible) ───────────────────

    /**
     * Completion rate by department.
     * Returns [department, totalEnrolled, totalCompleted].
     */
    @Query("SELECT e.user.department, COUNT(e), " +
           "SUM(CASE WHEN e.status = 'COMPLETED' THEN 1 ELSE 0 END) " +
           "FROM Enrollment e " +
           "WHERE e.user.department IS NOT NULL " +
           "  AND e.enrolledAt >= :from AND e.enrolledAt < :to " +
           "GROUP BY e.user.department")
    List<Object[]> completionRateByDeptInRange(
            @Param("from") LocalDateTime from,
            @Param("to")   LocalDateTime to);

    /**
     * Enrollments by course category.
     * Returns [category, count].
     */
    @Query("SELECT e.session.course.category, COUNT(e) " +
           "FROM Enrollment e " +
           "WHERE e.session.course.category IS NOT NULL " +
           "  AND e.enrolledAt >= :from AND e.enrolledAt < :to " +
           "GROUP BY e.session.course.category " +
           "ORDER BY COUNT(e) DESC")
    List<Object[]> enrollmentsByCategoryInRange(
            @Param("from") LocalDateTime from,
            @Param("to")   LocalDateTime to);

    /**
     * Completion rate by job title / role.
     * Returns [jobTitle, totalEnrolled, totalCompleted].
     */
    @Query("SELECT e.user.jobTitle, COUNT(e), " +
           "SUM(CASE WHEN e.status = 'COMPLETED' THEN 1 ELSE 0 END) " +
           "FROM Enrollment e " +
           "WHERE e.user.jobTitle IS NOT NULL " +
           "  AND e.enrolledAt >= :from AND e.enrolledAt < :to " +
           "GROUP BY e.user.jobTitle")
    List<Object[]> completionRateByRoleInRange(
            @Param("from") LocalDateTime from,
            @Param("to")   LocalDateTime to);
}

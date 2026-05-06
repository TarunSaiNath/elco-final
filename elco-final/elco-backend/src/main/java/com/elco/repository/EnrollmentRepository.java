package com.elco.repository;

import com.elco.entity.Enrollment;
import com.elco.entity.enums.EnrollmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    Optional<Enrollment> findByUserIdAndSessionId(Long userId, Long sessionId);
    boolean existsByUserIdAndSessionId(Long userId, Long sessionId);
    Page<Enrollment> findByUserId(Long userId, Pageable pageable);
    List<Enrollment> findByUserId(Long userId);
    Page<Enrollment> findBySessionId(Long sessionId, Pageable pageable);
    List<Enrollment> findBySessionId(Long sessionId);
    List<Enrollment> findByUserIdAndStatus(Long userId, EnrollmentStatus status);

    @Query("SELECT COUNT(e) FROM Enrollment e WHERE e.session.id = :sessionId AND e.status = 'ENROLLED'")
    long countActiveEnrollments(@Param("sessionId") Long sessionId);

    @Query("SELECT e FROM Enrollment e WHERE e.user.id = :userId AND e.session.course.id = :courseId")
    List<Enrollment> findByUserIdAndCourseId(@Param("userId") Long userId, @Param("courseId") Long courseId);

    @Query("SELECT e FROM Enrollment e WHERE e.status = 'ENROLLED' AND e.session.startDate BETWEEN :from AND :to")
    List<Enrollment> findUpcomingEnrollments(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("SELECT COUNT(e) FROM Enrollment e WHERE e.status = 'COMPLETED' AND e.completedAt >= :from")
    long countCompletionsSince(@Param("from") LocalDateTime from);

    @Query("SELECT e FROM Enrollment e WHERE e.user.department = :dept")
    List<Enrollment> findByDepartment(@Param("dept") String department);

    // US14 AC3: ROI queries
    // FIX: Removed CAST(e.completionScore AS double) - H2 does not support it.
    // AVG on Integer column returns Double natively in H2 and standard SQL.
    @Query("SELECT e.session.course.id, COUNT(e), " +
           "SUM(CASE WHEN e.status = 'COMPLETED' THEN 1 ELSE 0 END), " +
           "AVG(CASE WHEN e.status = 'COMPLETED' AND e.completionScore IS NOT NULL THEN e.completionScore ELSE NULL END) " +
           "FROM Enrollment e GROUP BY e.session.course.id")
    List<Object[]> findEnrollmentStatsByCourse();

    @Query("SELECT e.user.department, COUNT(e), " +
           "SUM(CASE WHEN e.status = 'COMPLETED' THEN 1 ELSE 0 END) " +
           "FROM Enrollment e WHERE e.user.department IS NOT NULL GROUP BY e.user.department")
    List<Object[]> findEnrollmentStatsByDepartment();
}

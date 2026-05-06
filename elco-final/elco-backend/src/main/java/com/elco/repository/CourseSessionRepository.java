package com.elco.repository;

import com.elco.entity.CourseSession;
import com.elco.entity.enums.SessionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CourseSessionRepository extends JpaRepository<CourseSession, Long> {

    Page<CourseSession> findByCourseId(Long courseId, Pageable pageable);

    List<CourseSession> findByCourseIdAndStatus(Long courseId, SessionStatus status);

    @Query("SELECT cs FROM CourseSession cs WHERE cs.instructor.id = :instructorId")
    Page<CourseSession> findByInstructorId(@Param("instructorId") Long instructorId, Pageable pageable);

    @Query("""
        SELECT cs FROM CourseSession cs
        WHERE cs.status = 'SCHEDULED'
        AND cs.startDate >= :from
        AND cs.startDate <= :to
        """)
    List<CourseSession> findScheduledBetween(
        @Param("from") LocalDateTime from,
        @Param("to") LocalDateTime to
    );

    @Query("SELECT cs FROM CourseSession cs WHERE cs.enrolledCount < cs.capacity AND cs.status = 'SCHEDULED'")
    List<CourseSession> findSessionsWithAvailableSeats();

    @Query("""
        SELECT cs FROM CourseSession cs
        WHERE cs.course.id = :courseId
        AND cs.status = 'SCHEDULED'
        AND cs.startDate > :now
        ORDER BY cs.startDate ASC
        """)
    List<CourseSession> findUpcomingByCourseId(@Param("courseId") Long courseId, @Param("now") LocalDateTime now);
}

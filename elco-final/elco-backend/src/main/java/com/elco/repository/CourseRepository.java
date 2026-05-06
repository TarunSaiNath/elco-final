package com.elco.repository;

import com.elco.entity.Course;
import com.elco.entity.enums.CourseStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface CourseRepository extends JpaRepository<Course, Long> {

    Page<Course> findByStatus(CourseStatus status, Pageable pageable);
    List<Course> findByStatus(CourseStatus status);
    List<Course> findByMandatoryTrueAndStatus(CourseStatus status);
    List<Course> findByInstructorId(Long instructorId);

    @Query("SELECT c FROM Course c WHERE c.instructor.id = :instructorId")
    Page<Course> findByInstructorId(@Param("instructorId") Long instructorId, Pageable pageable);

    // US01: keyword + category search — MySQL compatible
    @Query("SELECT c FROM Course c " +
           "WHERE c.status = com.elco.entity.enums.CourseStatus.PUBLISHED " +
           "AND (:keyword IS NULL " +
           "     OR LOWER(c.title)       LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "     OR LOWER(c.description) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "     OR LOWER(c.category)    LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND (:category IS NULL OR LOWER(c.category) = LOWER(:category))")
    Page<Course> searchCourses(
        @Param("keyword")  String keyword,
        @Param("category") String category,
        Pageable pageable
    );

    @Query("SELECT DISTINCT c.category FROM Course c " +
           "WHERE c.status = com.elco.entity.enums.CourseStatus.PUBLISHED " +
           "ORDER BY c.category")
    List<String> findDistinctCategories();

    @Query("SELECT c FROM Course c JOIN c.skillsTaught s " +
           "WHERE s.id IN :skillIds " +
           "AND c.status = com.elco.entity.enums.CourseStatus.PUBLISHED")
    List<Course> findBySkillsTaughtIds(@Param("skillIds") List<Long> skillIds);

    @Query("SELECT c FROM Course c " +
           "WHERE c.status = com.elco.entity.enums.CourseStatus.PUBLISHED " +
           "AND c.endOfLifeDate IS NOT NULL " +
           "AND c.endOfLifeDate <= :today")
    List<Course> findPublishedPastEndOfLife(@Param("today") LocalDate today);

    // US10 AC3: MySQL compatible — removed NULLS LAST (MySQL does not support it)
    @Query("SELECT DISTINCT c FROM Course c " +
           "JOIN c.skillsTaught s " +
           "WHERE s.id = :skillId " +
           "AND c.status = :status " +
           "ORDER BY c.rating DESC")
    List<Course> findBySkillIdAndStatus(
        @Param("skillId") Long skillId,
        @Param("status")  CourseStatus status
    );
}

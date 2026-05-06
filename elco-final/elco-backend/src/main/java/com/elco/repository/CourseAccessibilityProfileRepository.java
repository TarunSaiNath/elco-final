package com.elco.repository;

import com.elco.entity.CourseAccessibilityProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CourseAccessibilityProfileRepository extends JpaRepository<CourseAccessibilityProfile, Long> {

    Optional<CourseAccessibilityProfile> findByCourseId(Long courseId);

    boolean existsByCourseId(Long courseId);

    List<CourseAccessibilityProfile> findByWcagAaCompliantFalse();

    @Query("SELECT p FROM CourseAccessibilityProfile p WHERE p.achievedLevel IS NULL")
    List<CourseAccessibilityProfile> findNotChecked();

    @Query("SELECT COUNT(p) FROM CourseAccessibilityProfile p WHERE p.wcagAaCompliant = true")
    long countCompliant();

    @Query("SELECT COUNT(p) FROM CourseAccessibilityProfile p WHERE p.wcagAaCompliant = false")
    long countNonCompliant();

    @Query("SELECT COUNT(p) FROM CourseAccessibilityProfile p WHERE p.achievedLevel IS NULL")
    long countNotChecked();

    Page<CourseAccessibilityProfile> findByWcagAaCompliant(boolean compliant, Pageable pageable);
}

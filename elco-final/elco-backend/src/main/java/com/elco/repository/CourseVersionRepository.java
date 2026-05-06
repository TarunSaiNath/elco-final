package com.elco.repository;

import com.elco.entity.CourseVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CourseVersionRepository extends JpaRepository<CourseVersion, Long> {

    /** All versions for a course ordered newest-first */
    List<CourseVersion> findByCourseIdOrderByVersionNumberDesc(Long courseId);

    /** Latest version number for a course — used to compute the next */
    @Query("SELECT MAX(v.versionNumber) FROM CourseVersion v WHERE v.courseId = :courseId")
    Optional<Integer> findMaxVersionNumber(@Param("courseId") Long courseId);

    /** Specific version by course + version number (for rollback / diff) */
    Optional<CourseVersion> findByCourseIdAndVersionNumber(Long courseId, int versionNumber);
}

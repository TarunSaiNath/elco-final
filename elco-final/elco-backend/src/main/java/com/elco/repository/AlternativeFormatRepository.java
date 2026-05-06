package com.elco.repository;

import com.elco.entity.AlternativeFormat;
import com.elco.entity.enums.AlternativeFormatType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AlternativeFormatRepository extends JpaRepository<AlternativeFormat, Long> {

    List<AlternativeFormat> findByCourseIdAndActiveTrue(Long courseId);

    List<AlternativeFormat> findByCourseId(Long courseId);

    boolean existsByCourseIdAndFormatType(Long courseId, AlternativeFormatType type);

    /** Count of courses that have at least one of each format type. */
    @Query("SELECT a.formatType, COUNT(DISTINCT a.course.id) FROM AlternativeFormat a WHERE a.active = true GROUP BY a.formatType")
    List<Object[]> countCoursesByFormatType();

    List<AlternativeFormat> findByCourseIdAndFormatTypeAndActiveTrue(Long courseId, AlternativeFormatType type);
}

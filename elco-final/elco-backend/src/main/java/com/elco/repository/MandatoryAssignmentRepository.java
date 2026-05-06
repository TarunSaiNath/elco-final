package com.elco.repository;

import com.elco.entity.MandatoryAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MandatoryAssignmentRepository extends JpaRepository<MandatoryAssignment, Long> {

    List<MandatoryAssignment> findByActiveTrueAndCourseId(Long courseId);

    List<MandatoryAssignment> findByActiveTrue();

    /**
     * US05: Find all active assignments whose recurrence is not NONE.
     * Called nightly by the RecurrenceJob to check if a new cycle should start.
     */
    @Query("SELECT a FROM MandatoryAssignment a WHERE a.active = true AND a.recurrence <> 'NONE'")
    List<MandatoryAssignment> findActiveRecurring();

    /**
     * US05: Find assignments that target a given user based on their
     * orgUnit, role, or location. Used when checking compliance on login
     * or after course completion.
     *
     * A null targetXxx column means "matches any".
     */
    @Query("""
        SELECT a FROM MandatoryAssignment a
        WHERE a.active = true
        AND (:orgUnit   IS NULL OR a.targetOrgUnit   IS NULL OR a.targetOrgUnit   = :orgUnit)
        AND (:location  IS NULL OR a.targetLocation  IS NULL OR a.targetLocation  = :location)
        """)
    List<MandatoryAssignment> findMatchingForUser(
        @Param("orgUnit")  String orgUnit,
        @Param("location") String location
    );
}

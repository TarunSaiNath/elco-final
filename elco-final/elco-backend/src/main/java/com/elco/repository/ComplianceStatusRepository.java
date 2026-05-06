package com.elco.repository;

import com.elco.entity.ComplianceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ComplianceStatusRepository extends JpaRepository<ComplianceStatus, Long> {

    Optional<ComplianceStatus> findByUserIdAndAssignmentIdAndCycleStart(
        Long userId,
        Long assignmentId,
        java.time.LocalDate cycleStart
    );

    boolean existsByUserIdAndAssignmentIdAndCycleStart(
        Long userId,
        Long assignmentId,
        java.time.LocalDate cycleStart
    );

    List<ComplianceStatus> findByUserId(Long userId);

    List<ComplianceStatus> findByAssignmentId(Long assignmentId);

    List<ComplianceStatus> findByStatus(String status);

    /** US05: Non-compliance dashboard — all statuses with optional filter */
    @Query("""
        SELECT cs FROM ComplianceStatus cs
        WHERE (:status IS NULL OR cs.status = :status)
        AND (:orgUnit IS NULL OR cs.user.orgUnit = :orgUnit)
        ORDER BY cs.status ASC, cs.cycleDeadline ASC
        """)
    Page<ComplianceStatus> findFiltered(
        @Param("status")  String status,
        @Param("orgUnit") String orgUnit,
        Pageable pageable
    );

    /** US05: All non-compliant + pending statuses for a specific manager's team */
    @Query("""
        SELECT cs FROM ComplianceStatus cs
        WHERE cs.user.managerId = :managerId
        AND (:status IS NULL OR cs.status = :status)
        ORDER BY cs.status ASC
        """)
    List<ComplianceStatus> findByManagerId(
        @Param("managerId") Long managerId,
        @Param("status")    String status
    );

    /** US05: Used to calculate aggregate compliance counts per org unit */
    @Query("""
        SELECT cs.user.orgUnit, cs.status, COUNT(cs)
        FROM ComplianceStatus cs
        GROUP BY cs.user.orgUnit, cs.status
        """)
    List<Object[]> countByOrgUnitAndStatus();

    /** US05: Count per (managerId, status) for the manager-group widget */
    @Query("""
        SELECT cs.user.managerId, cs.status, COUNT(cs)
        FROM ComplianceStatus cs
        WHERE cs.user.managerId IS NOT NULL
        GROUP BY cs.user.managerId, cs.status
        """)
    List<Object[]> countByManagerAndStatus();

    /** US05: Exportable completion log — signed records for audit export */
    @Query("""
        SELECT cs FROM ComplianceStatus cs
        WHERE cs.status = 'COMPLIANT'
        AND (:orgUnit IS NULL OR cs.user.orgUnit = :orgUnit)
        AND cs.signatureToken IS NOT NULL
        ORDER BY cs.completedAt DESC
        """)
    List<ComplianceStatus> findSignedCompletions(@Param("orgUnit") String orgUnit);

    long countByAssignmentIdAndStatus(Long assignmentId, String status);
}

package com.elco.repository;

import com.elco.entity.DataSubjectRequest;
import com.elco.entity.enums.DsrStatus;
import com.elco.entity.enums.DsrType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface DataSubjectRequestRepository extends JpaRepository<DataSubjectRequest, Long> {

    List<DataSubjectRequest> findBySubjectUserId(Long userId);

    Page<DataSubjectRequest> findByStatus(DsrStatus status, Pageable pageable);

    @Query("""
        SELECT d FROM DataSubjectRequest d
        WHERE (:status IS NULL OR d.status = :status)
        AND (:type IS NULL OR d.requestType = :type)
        ORDER BY d.submittedAt DESC
        """)
    Page<DataSubjectRequest> findFiltered(
        @Param("status") DsrStatus status,
        @Param("type") DsrType type,
        Pageable pageable);

    /** US16 AC3: find DSRs past their 30-day SLA deadline. */
    @Query("""
        SELECT d FROM DataSubjectRequest d
        WHERE d.status IN ('PENDING', 'IN_REVIEW')
        AND d.dueDate < :now
        """)
    List<DataSubjectRequest> findOverdue(@Param("now") LocalDateTime now);

    long countByStatus(DsrStatus status);

    boolean existsBySubjectUserIdAndLegalHoldTrue(Long userId);

    @Query("SELECT COUNT(DISTINCT d.subjectUserId) FROM DataSubjectRequest d WHERE d.legalHold = true")
    long countUsersOnLegalHold();
}

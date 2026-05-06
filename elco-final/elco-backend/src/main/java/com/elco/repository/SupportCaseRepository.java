package com.elco.repository;
import com.elco.entity.SupportCase;
import com.elco.entity.enums.CaseStatus;
import com.elco.entity.enums.Priority;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SupportCaseRepository extends JpaRepository<SupportCase, Long> {
    Page<SupportCase> findByUserId(Long userId, Pageable pageable);
    Page<SupportCase> findByStatus(CaseStatus status, Pageable pageable);
    Page<SupportCase> findByAssignedToId(Long assignedToId, Pageable pageable);

    @Query("""
        SELECT sc FROM SupportCase sc
        WHERE sc.user.managerId = :managerId
        AND (:status IS NULL OR sc.status = :status)
        """)
    Page<SupportCase> findByUserManagerId(
        @Param("managerId") Long managerId,
        @Param("status") CaseStatus status,
        Pageable pageable);

    @Query("SELECT sc FROM SupportCase sc WHERE (:status IS NULL OR sc.status = :status) AND (:priority IS NULL OR sc.priority = :priority)")
    Page<SupportCase> findFiltered(@Param("status") CaseStatus status, @Param("priority") Priority priority, Pageable pageable);

    @Query("SELECT COUNT(sc) FROM SupportCase sc WHERE sc.status IN ('OPEN', 'IN_PROGRESS')")
    long countOpen();

    boolean existsByCaseNumber(String caseNumber);

    List<SupportCase> findBySlaDeadlineBeforeAndStatusInAndSlaBreachedFalse(
        LocalDateTime deadline, List<CaseStatus> statuses);
}

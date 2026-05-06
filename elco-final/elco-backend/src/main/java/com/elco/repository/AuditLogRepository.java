package com.elco.repository;

import com.elco.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    Page<AuditLog> findByUserId(Long userId, Pageable pageable);

    Page<AuditLog> findByEntityTypeAndEntityId(String entityType, String entityId, Pageable pageable);

    @Query("""
        SELECT al FROM AuditLog al
        WHERE (:userId IS NULL OR al.userId = :userId)
        AND (:action IS NULL OR al.action = :action)
        AND al.timestamp BETWEEN :from AND :to
        ORDER BY al.timestamp DESC
        """)
    Page<AuditLog> findFiltered(
        @Param("userId") Long userId,
        @Param("action") String action,
        @Param("from") LocalDateTime from,
        @Param("to") LocalDateTime to,
        Pageable pageable
    );

    /** US16 AC1: count records older than cutoff (for breach detection). */
    @Query("SELECT COUNT(al) FROM AuditLog al WHERE al.timestamp < :cutoff")
    long countOlderThan(@Param("cutoff") LocalDateTime cutoff);

    /** US16 AC1: find oldest record for breach reporting. */
    @Query("SELECT MIN(al.timestamp) FROM AuditLog al")
    LocalDateTime findOldestTimestamp();

    /** US16 AC1: bulk-delete records older than retention cutoff. */
    @Modifying
    @Query("DELETE FROM AuditLog al WHERE al.timestamp < :cutoff")
    int deleteOlderThan(@Param("cutoff") LocalDateTime cutoff);
}

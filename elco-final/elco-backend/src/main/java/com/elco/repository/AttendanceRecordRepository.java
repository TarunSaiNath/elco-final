package com.elco.repository;

import com.elco.entity.AttendanceRecord;
import com.elco.entity.enums.AttendanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, Long> {

    List<AttendanceRecord> findBySessionId(Long sessionId);

    Optional<AttendanceRecord> findBySessionIdAndUserId(Long sessionId, Long userId);

    @Query("SELECT COUNT(a) FROM AttendanceRecord a WHERE a.session.id = :sessionId AND a.status = :status")
    long countBySessionIdAndStatus(@Param("sessionId") Long sessionId, @Param("status") AttendanceStatus status);

    List<AttendanceRecord> findByUserId(Long userId);
}

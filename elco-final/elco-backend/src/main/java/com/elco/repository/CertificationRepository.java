package com.elco.repository;

import com.elco.entity.Certification;
import com.elco.entity.enums.CertificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface CertificationRepository extends JpaRepository<Certification, Long> {

    Page<Certification> findByUserId(Long userId, Pageable pageable);
    List<Certification> findByUserId(Long userId);
    Optional<Certification> findByCertificateNumber(String certificateNumber);
    List<Certification> findByUserIdAndStatus(Long userId, CertificationStatus status);
    Optional<Certification> findByUserIdAndCourseId(Long userId, Long courseId);
    boolean existsByUserIdAndCourseId(Long userId, Long courseId);

    /** US04: needed to detect duplicate cert numbers during bulk validation */
    boolean existsByCertificateNumber(String certificateNumber);

    List<Certification> findByExpiryDateAndStatus(LocalDate date, CertificationStatus status);
    List<Certification> findByExpiryDateBeforeAndStatus(LocalDate date, CertificationStatus status);

    @Query("SELECT c FROM Certification c WHERE c.status = 'ACTIVE' AND c.expiryDate <= :date")
    List<Certification> findExpiringSoon(@Param("date") LocalDate date);

    @Query("SELECT COUNT(c) FROM Certification c WHERE c.status = 'ACTIVE'")
    long countActive();

    @Query("SELECT COUNT(c) FROM Certification c WHERE c.user.id = :userId AND c.status = 'ACTIVE'")
    long countActiveByUserId(@Param("userId") Long userId);

    @Query("SELECT COUNT(c) FROM Certification c WHERE c.user.id = :userId AND c.status = 'ACTIVE' AND c.expiryDate <= :date")
    long countExpiringSoonByUserId(@Param("userId") Long userId, @Param("date") LocalDate date);

    /**
     * US04: Admin list – all certifications with optional status filter,
     * sorted newest first. Used by the compliance dashboard.
     */
    @Query("""
        SELECT c FROM Certification c
        WHERE (:status IS NULL OR c.status = :status)
        ORDER BY c.issuedDate DESC
        """)
    Page<Certification> findAllFiltered(
        @Param("status") CertificationStatus status,
        Pageable pageable
    );
}

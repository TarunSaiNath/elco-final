package com.elco.repository;

import com.elco.entity.ProctoringIncident;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProctoringIncidentRepository extends JpaRepository<ProctoringIncident, Long> {

    List<ProctoringIncident> findByAttemptId(Long attemptId);

    Page<ProctoringIncident> findByResolvedFalseOrderByOccurredAtDesc(Pageable pageable);

    @Query("SELECT COUNT(i) FROM ProctoringIncident i WHERE i.resolved = false")
    long countOpenIncidents();

    List<ProctoringIncident> findByAttemptIdOrderByOccurredAtAsc(Long attemptId);
}

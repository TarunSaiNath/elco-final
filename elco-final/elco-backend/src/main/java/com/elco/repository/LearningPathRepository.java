package com.elco.repository;

import com.elco.entity.LearningPath;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LearningPathRepository extends JpaRepository<LearningPath, Long> {

    Page<LearningPath> findByActiveTrue(Pageable pageable);

    List<LearningPath> findByActiveTrue();

    List<LearningPath> findByTargetRole(String targetRole);

    List<LearningPath> findByActiveTrueAndTargetRole(String targetRole);
}

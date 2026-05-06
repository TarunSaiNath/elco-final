package com.elco.repository;

import com.elco.entity.SessionTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SessionTemplateRepository extends JpaRepository<SessionTemplate, Long> {
    List<SessionTemplate> findByActiveTrue();
}

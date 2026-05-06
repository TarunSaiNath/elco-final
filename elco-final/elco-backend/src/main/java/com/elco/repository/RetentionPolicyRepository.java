package com.elco.repository;

import com.elco.entity.RetentionPolicy;
import com.elco.entity.enums.DataType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RetentionPolicyRepository extends JpaRepository<RetentionPolicy, Long> {
    Optional<RetentionPolicy> findByDataType(DataType dataType);
    List<RetentionPolicy> findByAutoPurgeEnabledTrue();
}

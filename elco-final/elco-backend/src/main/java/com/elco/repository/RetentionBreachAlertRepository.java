package com.elco.repository;

import com.elco.entity.RetentionBreachAlert;
import com.elco.entity.enums.DataType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RetentionBreachAlertRepository extends JpaRepository<RetentionBreachAlert, Long> {

    List<RetentionBreachAlert> findByResolvedFalse();

    Page<RetentionBreachAlert> findByResolvedFalseOrderByCreatedAtDesc(Pageable pageable);

    @Query("SELECT COUNT(a) FROM RetentionBreachAlert a WHERE a.resolved = false")
    long countUnresolved();

    boolean existsByDataTypeAndResolvedFalse(DataType dataType);
}

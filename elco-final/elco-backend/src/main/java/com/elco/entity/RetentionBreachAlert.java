package com.elco.entity;

import com.elco.entity.enums.DataType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * US16 AC3: Policy breach alerts and reports.
 * Created whenever the purge job detects records that have exceeded
 * their configured retention period and auto-purge is disabled.
 */
@Entity
@Table(name = "retention_breach_alerts", indexes = {
    @Index(name = "idx_breach_data_type",  columnList = "data_type"),
    @Index(name = "idx_breach_resolved",   columnList = "resolved"),
    @Index(name = "idx_breach_created_at", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
public class RetentionBreachAlert extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "data_type", nullable = false, length = 50)
    private DataType dataType;

    @Column(name = "record_count", nullable = false)
    private long recordCount;

    @Column(name = "policy_retention_days", nullable = false)
    private int policyRetentionDays;

    @Column(name = "oldest_record_date")
    private LocalDateTime oldestRecordDate;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "resolved")
    private boolean resolved = false;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by", length = 100)
    private String resolvedBy;

    @Column(name = "resolution_action", length = 500)
    private String resolutionAction;
}

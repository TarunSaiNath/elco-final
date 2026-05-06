package com.elco.entity;

import com.elco.entity.enums.DataType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * US16 AC1: Configurable retention schedules per data type.
 * Admin can define how long each category of data (audit logs,
 * enrollments, certifications, PII) is kept before auto-purge.
 */
@Entity
@Table(name = "retention_policies",
    uniqueConstraints = @UniqueConstraint(columnNames = "data_type"))
@Getter
@Setter
@NoArgsConstructor
public class RetentionPolicy extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "data_type", nullable = false, length = 50)
    private DataType dataType;

    /** How many days to retain records of this type. */
    @Column(name = "retention_days", nullable = false)
    private int retentionDays;

    /** If true the scheduled purge job will actually delete records. */
    @Column(name = "auto_purge_enabled")
    private boolean autoPurgeEnabled = false;

    /** Free-text description of the policy purpose / legal basis. */
    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "last_purge_run_at")
    private LocalDateTime lastPurgeRunAt;

    @Column(name = "last_purge_count")
    private Long lastPurgeCount = 0L;

    /** Who last modified this policy. */
    @Column(name = "updated_by_name", length = 100)
    private String updatedByName;
}

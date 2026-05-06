package com.elco.entity;

import com.elco.entity.enums.IncidentType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * US06 AC2: Records a single proctoring or identity-integrity incident
 * during a quiz attempt. Each incident is immutable once created —
 * resolution is recorded via separate resolvedAt / resolvedBy fields
 * rather than by editing the incident.
 */
@Entity
@Table(name = "proctoring_incidents", indexes = {
    @Index(name = "idx_incident_attempt",  columnList = "attempt_id"),
    @Index(name = "idx_incident_resolved", columnList = "resolved"),
    @Index(name = "idx_incident_type",     columnList = "incident_type")
})
@Getter
@Setter
@NoArgsConstructor
public class ProctoringIncident extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attempt_id", nullable = false)
    private QuizAttempt attempt;

    @Enumerated(EnumType.STRING)
    @Column(name = "incident_type", nullable = false, length = 30)
    private IncidentType incidentType;

    @Column(name = "description", nullable = false, length = 1000)
    private String description;

    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;

    /** Reported automatically by the client or manually by an instructor. */
    @Column(name = "auto_detected")
    private boolean autoDetected = false;

    /** True once an instructor / admin has reviewed and closed the incident. */
    @Column(name = "resolved")
    private boolean resolved = false;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by", length = 100)
    private String resolvedBy;

    @Column(name = "resolution_notes", length = 1000)
    private String resolutionNotes;

    /** Severity: LOW / MEDIUM / HIGH */
    @Column(name = "severity", length = 10)
    private String severity = "MEDIUM";

    @PrePersist
    protected void setTimestamp() {
        if (occurredAt == null) occurredAt = LocalDateTime.now();
    }
}

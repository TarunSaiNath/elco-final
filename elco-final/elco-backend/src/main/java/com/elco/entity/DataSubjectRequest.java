package com.elco.entity;

import com.elco.entity.enums.DsrStatus;
import com.elco.entity.enums.DsrType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * US16 AC2: Legal hold capability and export for DSRs.
 * Tracks Data Subject Requests (GDPR Article 15 access,
 * Article 17 erasure / right-to-be-forgotten).
 */
@Entity
@Table(name = "data_subject_requests", indexes = {
    @Index(name = "idx_dsr_user",   columnList = "subject_user_id"),
    @Index(name = "idx_dsr_status", columnList = "status"),
    @Index(name = "idx_dsr_type",   columnList = "request_type")
})
@Getter
@Setter
@NoArgsConstructor
public class DataSubjectRequest extends BaseEntity {

    /** The user whose data is being requested / erased. */
    @Column(name = "subject_user_id", nullable = false)
    private Long subjectUserId;

    @Column(name = "subject_email", nullable = false, length = 100)
    private String subjectEmail;

    @Column(name = "subject_name", nullable = false, length = 200)
    private String subjectName;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_type", nullable = false, length = 20)
    private DsrType requestType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private DsrStatus status = DsrStatus.PENDING;

    /** Free-text reason submitted by the user or admin. */
    @Column(name = "reason", length = 1000)
    private String reason;

    /** Admin notes / resolution details. */
    @Column(name = "resolution_notes", length = 2000)
    private String resolutionNotes;

    /** For ACCESS requests: JSON snapshot of all user data. */
    @Lob
    @Column(name = "exported_data")
    private String exportedData;

    /** Who processed the request. */
    @Column(name = "processed_by", length = 100)
    private String processedBy;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    /** SLA deadline — 30 days from submission (GDPR mandate). */
    @Column(name = "due_date")
    private LocalDateTime dueDate;

    /** If true, this user's records are under legal hold — no auto-purge. */
    @Column(name = "legal_hold")
    private boolean legalHold = false;

    @PrePersist
    protected void onCreate() {
        if (submittedAt == null) submittedAt = LocalDateTime.now();
        if (dueDate == null) dueDate = submittedAt.plusDays(30);
    }
}

package com.elco.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * US05 – Tracks whether a specific user has met a mandatory assignment
 * for the current compliance cycle.
 *
 * One row per (user, mandatoryAssignment) pair.
 * The RecurrenceJob resets/creates these at the start of each new cycle.
 *
 * Acceptance criteria satisfied:
 *   ✅ "Non-compliance dashboards by org/manager" — queried by manager/org
 *   ✅ "Assignment supports recurrence and grace periods" — cycleStart/Due/Deadline fields
 *   ✅ "Exportable completion logs with digital signatures" — this is the source for exports
 */
@Entity
@Table(
    name = "compliance_statuses",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_compliance_user_assignment_cycle",
        columnNames = {"user_id", "assignment_id", "cycle_start"}
    )
)
@Getter
@Setter
@NoArgsConstructor
public class ComplianceStatus extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id", nullable = false)
    private MandatoryAssignment assignment;

    /**
     * PENDING   – not yet completed, within grace window
     * COMPLIANT – completed within the current cycle
     * NON_COMPLIANT – grace period passed, not completed
     * WAIVED    – explicitly waived by an admin (overrides non-compliant)
     */
    @Column(name = "status", nullable = false, length = 20)
    private String status = "PENDING";

    /** Cycle window start (copied from the assignment at row creation) */
    @Column(name = "cycle_start")
    private LocalDate cycleStart;

    /** Cycle due date (copied from assignment, before grace period) */
    @Column(name = "cycle_due")
    private LocalDate cycleDue;

    /** Hard deadline = cycleDue + gracePeriodDays */
    @Column(name = "cycle_deadline")
    private LocalDate cycleDeadline;

    /** When the user completed the course (null if still pending) */
    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /** Score achieved if applicable */
    @Column(name = "completion_score")
    private Integer completionScore;

    /** Admin-provided note when waiving */
    @Column(name = "waiver_note", length = 500)
    private String waiverNote;

    /**
     * Digital-signature token (SHA-256 of userId|courseId|completedAt|score).
     * Allows audit reports to prove the log has not been tampered with.
     * Satisfies: "Exportable completion logs with digital signatures for audits"
     */
    @Column(name = "signature_token", length = 64)
    private String signatureToken;
}

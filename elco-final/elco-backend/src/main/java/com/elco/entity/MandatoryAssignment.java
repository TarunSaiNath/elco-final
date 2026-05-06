package com.elco.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * US05 – Represents a rule that assigns a mandatory course to a scope
 * (org-unit, role, or location) with recurrence scheduling and a grace period.
 *
 * Acceptance criteria satisfied:
 *   ✅ "Assignment supports recurrence (annual/quarterly) and grace periods"
 *
 * When the RecurrenceJob fires it uses this entity to generate the next
 * due-date window and marks non-compliant users.
 */
@Entity
@Table(name = "mandatory_assignments")
@Getter
@Setter
@NoArgsConstructor
public class MandatoryAssignment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    // ── Targeting scope (at least one must be set) ────────────────────────
    /** Target a specific org unit (e.g. "Operations"). Null = all org units */
    @Column(name = "target_org_unit", length = 100)
    private String targetOrgUnit;

    /** Target a specific role name (e.g. "ROLE_LEARNER"). Null = all roles */
    @Column(name = "target_role", length = 100)
    private String targetRole;

    /** Target a specific office location. Null = all locations */
    @Column(name = "target_location", length = 100)
    private String targetLocation;

    // ── Recurrence ────────────────────────────────────────────────────────
    /**
     * NONE | ANNUAL | QUARTERLY
     * NONE  – one-time assignment (never recurs)
     * ANNUAL – recurs every 12 months from the anchor date
     * QUARTERLY – recurs every 3 months from the anchor date
     */
    @Column(name = "recurrence", nullable = false, length = 20)
    private String recurrence = "ANNUAL";

    /**
     * The date from which recurrence is calculated.
     * For a new assignment this defaults to today.
     * After each cycle the job advances it by the recurrence interval.
     */
    @Column(name = "recurrence_anchor", nullable = false)
    private LocalDate recurrenceAnchor;

    /**
     * Grace period in days after the due date before a user is flagged
     * as non-compliant.  Default 14 days.
     */
    @Column(name = "grace_period_days", nullable = false)
    private int gracePeriodDays = 14;

    // ── Current cycle window ──────────────────────────────────────────────
    /** Start of the current compliance window (= recurrence anchor for this cycle) */
    @Column(name = "current_cycle_start")
    private LocalDate currentCycleStart;

    /** Due date for the current cycle (= cycleStart + recurrence interval) */
    @Column(name = "current_cycle_due")
    private LocalDate currentCycleDue;

    /** Soft deadline (= currentCycleDue + gracePeriodDays) */
    @Column(name = "current_cycle_deadline")
    private LocalDate currentCycleDeadline;

    // ── Metadata ──────────────────────────────────────────────────────────
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_by_username", length = 50)
    private String createdByUsername;

    @Column(name = "notes", length = 500)
    private String notes;
}

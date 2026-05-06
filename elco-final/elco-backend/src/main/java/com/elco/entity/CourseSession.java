package com.elco.entity;

import com.elco.entity.enums.SessionStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "course_sessions")
@Getter
@Setter
@NoArgsConstructor
public class CourseSession extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "instructor_id")
    private User instructor;

    /** US08 AC1: session may be created from a template */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id")
    private SessionTemplate template;

    @Column(name = "start_date", nullable = false)
    private LocalDateTime startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDateTime endDate;

    @Column(name = "location", length = 200)
    private String location;

    @Column(name = "is_virtual")
    private boolean virtual = false;

    @Column(name = "virtual_link", length = 500)
    private String virtualLink;

    @Column(name = "capacity", nullable = false)
    private int capacity;

    @Column(name = "enrolled_count")
    private int enrolledCount = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SessionStatus status = SessionStatus.SCHEDULED;

    @Column(name = "notes", length = 1000)
    private String notes;

    /** US08 AC1: reusable agenda from template or custom */
    @Column(name = "agenda", length = 5000)
    private String agenda;

    /** US08 AC1: reusable materials list */
    @Column(name = "materials", length = 5000)
    private String materials;

    /** US08 AC2: QR / one-time attendance code */
    @Column(name = "attendance_code", length = 100, unique = true)
    private String attendanceCode;

    @Column(name = "attendance_code_expires_at")
    private LocalDateTime attendanceCodeExpiresAt;

    /** US08 AC3: whether post-session survey has been sent */
    @Column(name = "survey_sent")
    private boolean surveySent = false;

    @Column(name = "survey_sent_at")
    private LocalDateTime surveySentAt;

    public int getAvailableSeats() {
        return capacity - enrolledCount;
    }

    public boolean hasAvailableSeats() {
        return enrolledCount < capacity;
    }
}

package com.elco.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * US13 AC2: Persists a scheduled KPI report subscriber.
 * WEEKLY  = every Monday 07:00
 * MONTHLY = 1st of each month 07:00
 */
@Entity
@Table(name = "scheduled_report_configs")
@Getter @Setter @NoArgsConstructor
public class ScheduledReportConfig extends BaseEntity {

    @Column(name = "recipient_email", nullable = false, length = 150)
    private String recipientEmail;

    @Column(name = "recipient_name", length = 150)
    private String recipientName;

    @Column(name = "schedule", nullable = false, length = 20)
    private String schedule = "MONTHLY";

    @Column(name = "active")
    private boolean active = true;

    @Column(name = "last_sent_at")
    private LocalDateTime lastSentAt;

    @Column(name = "next_send_at")
    private LocalDateTime nextSendAt;
}

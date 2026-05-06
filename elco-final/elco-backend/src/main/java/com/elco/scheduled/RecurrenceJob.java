package com.elco.scheduled;

import com.elco.service.ComplianceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * US05 – Nightly job that advances recurrence cycles and marks overdue
 * users as NON_COMPLIANT.
 *
 * Acceptance criterion: "Assignment supports recurrence (annual/quarterly) and grace periods"
 *
 * Runs at 01:00 AM every day (after CertificationReminderJob at 00:30).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecurrenceJob {

    private final ComplianceService complianceService;

    @Scheduled(cron = "0 0 1 * * *")
    public void processRecurrence() {
        log.info("RecurrenceJob: processing mandatory training recurrence cycles...");
        try {
            complianceService.processRecurrenceCycles();
            log.info("RecurrenceJob: completed.");
        } catch (Exception e) {
            log.error("RecurrenceJob: error during cycle processing: {}", e.getMessage(), e);
        }
    }
}

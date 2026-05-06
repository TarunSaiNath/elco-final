package com.elco.scheduled;

import com.elco.service.ScheduledReportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * US13 AC2: Scheduled KPI CSV report dispatcher.
 *  WEEKLY  → every Monday at 07:00
 *  MONTHLY → 1st of every month at 07:00
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KpiReportJob {

    private final ScheduledReportService scheduledReportService;

    @Scheduled(cron = "0 0 7 * * MON")
    public void dispatchWeekly() {
        log.info("=== KPI REPORT JOB: dispatching WEEKLY ===");
        try { scheduledReportService.dispatchSchedule("WEEKLY"); }
        catch (Exception e) { log.error("Weekly dispatch failed: {}", e.getMessage()); }
    }

    @Scheduled(cron = "0 0 7 1 * *")
    public void dispatchMonthly() {
        log.info("=== KPI REPORT JOB: dispatching MONTHLY ===");
        try { scheduledReportService.dispatchSchedule("MONTHLY"); }
        catch (Exception e) { log.error("Monthly dispatch failed: {}", e.getMessage()); }
    }
}

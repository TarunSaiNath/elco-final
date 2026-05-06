package com.elco.scheduled;

import com.elco.entity.enums.DataType;
import com.elco.repository.RetentionPolicyRepository;
import com.elco.service.DataPrivacyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * US16 AC1 + AC3: Scheduled retention purge and breach detection.
 *
 * Runs nightly at 02:00.
 * 1. Checks all retention policies — auto-purges if enabled.
 * 2. Creates breach alerts for any data type exceeding retention policy.
 * 3. Marks overdue DSRs (US16 AC2).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RetentionPurgeJob {

    private final RetentionPolicyRepository policyRepo;
    private final DataPrivacyService privacyService;

    /** Nightly at 02:00 — auto-purge + breach detection. */
    @Scheduled(cron = "0 0 2 * * *")
    public void runNightlyRetentionCheck() {
        log.info("=== Nightly retention check starting ===");

        // US16 AC1: run purge for every data type that has auto-purge enabled
        for (DataType type : DataType.values()) {
            policyRepo.findByDataType(type).ifPresent(policy -> {
                if (policy.isAutoPurgeEnabled()) {
                    try {
                        var report = privacyService.runPurge(type, false);
                        log.info("Auto-purge [{}]: {} records purged", type, report.getRecordsPurged());
                    } catch (Exception e) {
                        log.error("Auto-purge failed for {}: {}", type, e.getMessage());
                    }
                }
            });
        }

        // US16 AC3: detect breaches for policies where auto-purge is OFF
        try {
            privacyService.checkRetentionBreaches();
            log.info("Retention breach check completed");
        } catch (Exception e) {
            log.error("Retention breach check failed: {}", e.getMessage());
        }

        // US16 AC2: mark overdue DSRs
        try {
            privacyService.markOverdueDsrs();
        } catch (Exception e) {
            log.error("DSR overdue check failed: {}", e.getMessage());
        }

        log.info("=== Nightly retention check complete ===");
    }
}

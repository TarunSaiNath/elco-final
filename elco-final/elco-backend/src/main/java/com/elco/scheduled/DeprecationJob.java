package com.elco.scheduled;

import com.elco.service.CourseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * US07 – Nightly job that automatically archives courses whose
 * endOfLifeDate has passed.
 *
 * Acceptance criterion:
 *   ✅ "Deprecation policy that auto-unpublishes at end-of-life"
 *
 * Runs at 02:00 AM every night.
 * The actual logic lives in CourseService.autoArchiveExpiredCourses()
 * so it can also be triggered from tests or the admin panel.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeprecationJob {

    private final CourseService courseService;

    @Scheduled(cron = "0 0 2 * * *")
    public void archiveExpiredCourses() {
        log.info("DeprecationJob: checking for courses past end-of-life...");
        try {
            int count = courseService.autoArchiveExpiredCourses();
            if (count > 0) {
                log.info("DeprecationJob: auto-archived {} course(s).", count);
            } else {
                log.debug("DeprecationJob: no courses to archive today.");
            }
        } catch (Exception e) {
            log.error("DeprecationJob: error during auto-archival: {}", e.getMessage(), e);
        }
    }
}

package com.elco.scheduled;

import com.elco.entity.SupportCase;
import com.elco.entity.enums.CaseStatus;
import com.elco.repository.SupportCaseRepository;
import com.elco.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** US11-01: Hourly SLA breach detection and alerting */
@Slf4j
@Component
@RequiredArgsConstructor
public class SlaAlertJob {

    private final SupportCaseRepository supportCaseRepository;
    private final EmailService emailService;

    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void checkSlaBreaches() {
        List<SupportCase> overdue = supportCaseRepository
                .findBySlaDeadlineBeforeAndStatusInAndSlaBreachedFalse(
                        LocalDateTime.now(), List.of(CaseStatus.OPEN, CaseStatus.IN_PROGRESS));
        for (SupportCase sc : overdue) {
            sc.setSlaBreached(true);
            supportCaseRepository.save(sc);
            log.warn("SLA breached: {}", sc.getCaseNumber());
            if (sc.getAssignedTo() != null) {
                try {
                    emailService.sendSlaBreachAlert(
                            sc.getAssignedTo().getEmail(), sc.getAssignedTo().getFullName(),
                            sc.getCaseNumber(), sc.getTitle());
                } catch (Exception e) {
                    log.error("SLA alert failed for case {}: {}", sc.getCaseNumber(), e.getMessage());
                }
            }
        }
        if (!overdue.isEmpty()) log.info("Processed {} SLA breaches", overdue.size());
    }
}

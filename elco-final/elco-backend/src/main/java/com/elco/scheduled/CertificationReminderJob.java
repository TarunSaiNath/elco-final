package com.elco.scheduled;

import com.elco.entity.Certification;
import com.elco.entity.enums.CertificationStatus;
import com.elco.repository.CertificationRepository;
import com.elco.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/** US04-01: Daily certification expiry reminder scheduler */
@Slf4j
@Component
@RequiredArgsConstructor
public class CertificationReminderJob {

    private final CertificationRepository certificationRepository;
    private final EmailService emailService;

    @Value("${elco.certification.reminder-days:60,30,7}")
    private String reminderDaysConfig;

    @Scheduled(cron = "0 0 8 * * *")
    public void sendExpiryReminders() {
        for (String part : reminderDaysConfig.split(",")) {
            int days = Integer.parseInt(part.trim());
            LocalDate targetDate = LocalDate.now().plusDays(days);
            List<Certification> expiring = certificationRepository
                    .findByExpiryDateAndStatus(targetDate, CertificationStatus.ACTIVE);
            log.info("Reminder check: {} certs expiring in {} days", expiring.size(), days);
            for (Certification cert : expiring) {
                try {
                    emailService.sendCertificationExpiryReminder(
                            cert.getUser().getEmail(), cert.getUser().getFullName(),
                            cert.getCourse().getTitle(), cert.getExpiryDate(), days);
                } catch (Exception e) {
                    log.error("Reminder failed for cert {}: {}", cert.getId(), e.getMessage());
                }
            }
        }
    }

    @Scheduled(cron = "0 30 0 * * *")
    public void markExpiredCertifications() {
        List<Certification> expired = certificationRepository
                .findByExpiryDateBeforeAndStatus(LocalDate.now(), CertificationStatus.ACTIVE);
        for (Certification cert : expired) {
            cert.setStatus(CertificationStatus.EXPIRED);
        }
        if (!expired.isEmpty()) {
            certificationRepository.saveAll(expired);
            log.info("Marked {} certifications as expired", expired.size());
        }
    }
}

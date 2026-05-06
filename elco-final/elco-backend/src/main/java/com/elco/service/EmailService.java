package com.elco.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;
import jakarta.mail.util.ByteArrayDataSource;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${elco.mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${elco.mail.from:noreply@elco.com}")
    private String fromAddress;

    @Value("${elco.app.base-url:http://localhost:3000}")
    private String appBaseUrl;

    @Async
    public void sendCertificationExpiryReminder(String to, String name, String courseTitle,
                                                 LocalDate expiryDate, int daysLeft) {
        String subject = "Certificate Expiring in " + daysLeft + " Days — " + courseTitle;
        String body = "Hi " + name + ",\n\nYour certification for \"" + courseTitle
                + "\" expires on " + expiryDate + " (" + daysLeft + " days from now).\n\n"
                + "Please renew at: " + appBaseUrl + "/certifications\n\nELCO Learning Platform";
        send(to, subject, body);
    }

    @Async
    public void sendWaitlistPromotion(String to, String name, String courseTitle) {
        String subject = "Seat Available — " + courseTitle;
        String body = "Hi " + name + ",\n\nA seat is now available for \"" + courseTitle
                + "\". You have been enrolled.\n\nELCO Learning Platform";
        send(to, subject, body);
    }

    @Async
    public void sendCourseDeprecationNotice(String to, String name, String courseTitle) {
        String subject = "Course Archived — " + courseTitle;
        String body = "Hi " + name + ",\n\n\"" + courseTitle
                + "\" has been archived. Please contact L&D for alternatives.\n\nELCO Learning Platform";
        send(to, subject, body);
    }

    @Async
    public void sendSlaBreachAlert(String to, String name, String caseNumber, String caseTitle) {
        String subject = "SLA Breach Alert — " + caseNumber;
        String body = "Hi " + name + ",\n\nCase " + caseNumber + " (\"" + caseTitle
                + "\") has exceeded its SLA deadline.\n\nELCO Learning Platform";
        send(to, subject, body);
    }

    @Async
    public void sendSessionSurveyEmail(String to, String name, String courseTitle,
                                       String sessionDate, String surveyToken) {
        String subject = "Share Your Feedback — " + courseTitle;
        String surveyUrl = appBaseUrl + "/survey/" + surveyToken;
        String body = "Hi " + name + ",\n\nThank you for attending \"" + courseTitle
                + "\" on " + sessionDate + ".\n\nFeedback link: " + surveyUrl
                + "\n\nELCO Learning Platform";
        send(to, subject, body);
    }

    /**
     * US13 AC2: KPI report as a CSV email attachment.
     * When mail is disabled, logs the report size to console instead.
     */
    @Async
    public void sendKpiReport(String to, String name, int year, String csvContent) {
        String subject  = "ELCO KPI Report — " + year;
        String filename = "elco-kpi-report-" + year + ".csv";
        String body = "Hi " + name + ",\n\n"
                + "Please find the ELCO KPI report for " + year + " attached.\n\n"
                + "Report includes:\n"
                + "  • Monthly enrollment, completion, and certification trends\n"
                + "  • Targets and variance analysis\n"
                + "  • Segmentation by department, course category, and role\n\n"
                + "View live KPIs at: " + appBaseUrl + "/kpi\n\n"
                + "ELCO Learning Platform";

        if (!mailEnabled) {
            log.info("KPI REPORT [mail disabled] To={} Subject={} size={}B",
                    to, subject, csvContent.getBytes(StandardCharsets.UTF_8).length);
            return;
        }

        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body);
            byte[] bytes = csvContent.getBytes(StandardCharsets.UTF_8);
            helper.addAttachment(filename, new ByteArrayDataSource(bytes, "text/csv"));
            mailSender.send(mime);
            log.info("KPI report sent to {} ({} bytes)", to, bytes.length);
        } catch (Exception e) {
            log.error("KPI report email failed to {}: {}", to, e.getMessage());
        }
    }

    // ── Internal simple sender ────────────────────────────────────────────────

    private void send(String to, String subject, String body) {
        if (!mailEnabled) {
            log.info("EMAIL [disabled] To={} Subject={}", to, subject);
            return;
        }
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(fromAddress);
            msg.setTo(to);
            msg.setSubject(subject);
            msg.setText(body);
            mailSender.send(msg);
        } catch (Exception e) {
            log.error("Email failed to {}: {}", to, e.getMessage());
        }
    }
}

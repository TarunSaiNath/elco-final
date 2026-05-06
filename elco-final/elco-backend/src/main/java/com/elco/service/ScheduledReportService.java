package com.elco.service;

import com.elco.dto.kpi.KpiTrendDTOs.*;
import com.elco.entity.ScheduledReportConfig;
import com.elco.exception.BusinessException;
import com.elco.exception.ResourceNotFoundException;
import com.elco.repository.ScheduledReportConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ScheduledReportService {

    private final ScheduledReportConfigRepository configRepo;
    private final KpiTrendService trendService;
    private final EmailService emailService;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public List<ScheduledReportConfigDTO> getAll() {
        return configRepo.findAll().stream().map(this::toDTO).collect(Collectors.toList());
    }

    @Transactional
    public ScheduledReportConfigDTO create(CreateReportConfigRequest req) {
        if (!List.of("WEEKLY", "MONTHLY").contains(
                req.getSchedule() != null ? req.getSchedule().toUpperCase() : "")) {
            throw new BusinessException("schedule must be WEEKLY or MONTHLY");
        }
        ScheduledReportConfig cfg = new ScheduledReportConfig();
        cfg.setRecipientEmail(req.getRecipientEmail());
        cfg.setRecipientName(req.getRecipientName() != null
                ? req.getRecipientName() : req.getRecipientEmail());
        cfg.setSchedule(req.getSchedule().toUpperCase());
        cfg.setActive(true);
        cfg.setNextSendAt(nextSend(req.getSchedule().toUpperCase()));
        return toDTO(configRepo.save(cfg));
    }

    @Transactional
    public ScheduledReportConfigDTO toggle(Long id) {
        ScheduledReportConfig cfg = find(id);
        cfg.setActive(!cfg.isActive());
        return toDTO(configRepo.save(cfg));
    }

    @Transactional
    public void delete(Long id) {
        find(id);
        configRepo.deleteById(id);
    }

    /** Send immediately to one config (also called by KpiReportJob). */
    @Transactional
    public void sendNow(Long id) {
        ScheduledReportConfig cfg = find(id);
        int year = LocalDate.now().getYear();
        String csv = trendService.generateCsvReport(year);
        emailService.sendKpiReport(cfg.getRecipientEmail(), cfg.getRecipientName(), year, csv);
        cfg.setLastSentAt(LocalDateTime.now());
        cfg.setNextSendAt(nextSend(cfg.getSchedule()));
        configRepo.save(cfg);
        log.info("KPI report sent to {} (config {})", cfg.getRecipientEmail(), id);
    }

    /** Dispatch to all active configs for the given schedule cadence. */
    @Transactional
    public void dispatchSchedule(String schedule) {
        List<ScheduledReportConfig> active = configRepo.findByScheduleAndActiveTrue(schedule);
        if (active.isEmpty()) return;
        int year = LocalDate.now().getYear();
        String csv = trendService.generateCsvReport(year); // build once
        for (ScheduledReportConfig cfg : active) {
            try {
                emailService.sendKpiReport(cfg.getRecipientEmail(), cfg.getRecipientName(), year, csv);
                cfg.setLastSentAt(LocalDateTime.now());
                cfg.setNextSendAt(nextSend(cfg.getSchedule()));
                configRepo.save(cfg);
            } catch (Exception ex) {
                log.error("Failed to dispatch KPI report to {}: {}",
                        cfg.getRecipientEmail(), ex.getMessage());
            }
        }
        log.info("Dispatched {} {} KPI reports", active.size(), schedule);
    }

    private LocalDateTime nextSend(String schedule) {
        return "WEEKLY".equals(schedule)
                ? LocalDate.now().plusWeeks(1).atTime(7, 0)
                : LocalDate.now().withDayOfMonth(1).plusMonths(1).atTime(7, 0);
    }

    private ScheduledReportConfig find(Long id) {
        return configRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "ScheduledReportConfig", "id", id));
    }

    private ScheduledReportConfigDTO toDTO(ScheduledReportConfig c) {
        return ScheduledReportConfigDTO.builder()
                .id(c.getId())
                .recipientEmail(c.getRecipientEmail())
                .recipientName(c.getRecipientName())
                .schedule(c.getSchedule())
                .active(c.isActive())
                .createdBy(c.getCreatedBy())
                .lastSentAt(c.getLastSentAt() != null ? c.getLastSentAt().format(FMT) : null)
                .nextSendAt(c.getNextSendAt() != null ? c.getNextSendAt().format(FMT) : null)
                .build();
    }
}

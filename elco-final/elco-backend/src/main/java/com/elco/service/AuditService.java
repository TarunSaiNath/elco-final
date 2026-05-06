package com.elco.service;

import com.elco.common.PagedResponse;
import com.elco.dto.audit.AuditLogDTO;
import com.elco.entity.AuditLog;
import com.elco.mapper.AuditLogMapper;
import com.elco.repository.AuditLogRepository;
import com.elco.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    @Async
    public void log(String action, String entityType, String entityId, String details) {
        try {
            AuditLog entry = new AuditLog();
            entry.setAction(action);
            entry.setEntityType(entityType);
            entry.setEntityId(entityId);
            entry.setDetails(details);
            entry.setSuccess(true);

            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof UserPrincipal up) {
                entry.setUserId(up.getId());
                entry.setUsername(up.getUsername());
            }

            auditLogRepository.save(entry);
        } catch (Exception e) {
            log.error("Failed to write audit log: {}", e.getMessage());
        }
    }

    @Async
    public void logFailure(String action, String entityType, String entityId, String details) {
        try {
            AuditLog entry = new AuditLog();
            entry.setAction(action);
            entry.setEntityType(entityType);
            entry.setEntityId(entityId);
            entry.setDetails(details);
            entry.setSuccess(false);

            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof UserPrincipal up) {
                entry.setUserId(up.getId());
                entry.setUsername(up.getUsername());
            }

            auditLogRepository.save(entry);
        } catch (Exception e) {
            log.error("Failed to write audit failure log: {}", e.getMessage());
        }
    }

    public PagedResponse<AuditLogDTO> getAuditLogs(Long userId, String action,
                                                    LocalDateTime from, LocalDateTime to,
                                                    int page, int size) {
        if (from == null) from = LocalDateTime.now().minusDays(30);
        if (to == null) to = LocalDateTime.now();

        PageRequest pageable = PageRequest.of(page, size, Sort.by("timestamp").descending());
        Page<AuditLog> logs = auditLogRepository.findFiltered(userId, action, from, to, pageable);
        return PagedResponse.from(logs.map(AuditLogMapper::toDTO));
    }
}

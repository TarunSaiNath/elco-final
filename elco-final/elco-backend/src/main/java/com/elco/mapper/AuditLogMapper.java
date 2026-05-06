package com.elco.mapper;

import com.elco.dto.audit.AuditLogDTO;
import com.elco.entity.AuditLog;

public class AuditLogMapper {

    public static AuditLogDTO toDTO(AuditLog log) {
        if (log == null) return null;

        return AuditLogDTO.builder()
                .id(log.getId())
                .userId(log.getUserId())
                .username(log.getUsername())
                .action(log.getAction())
                .entityType(log.getEntityType())
                .entityId(log.getEntityId())
                .details(log.getDetails())
                .ipAddress(log.getIpAddress())
                .success(log.isSuccess())
                .timestamp(log.getTimestamp())
                .build();
    }

    private AuditLogMapper() {}
}

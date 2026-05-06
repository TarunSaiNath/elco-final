package com.elco.dto.session;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionTemplateDTO {
    private Long id;
    private String name;
    private String description;
    private String agenda;
    private String materials;
    private Integer defaultCapacity;
    private Integer defaultDurationHours;
    private boolean virtual;
    private String defaultLocation;
    private String notes;
    private boolean active;
    private LocalDateTime createdAt;
    private String createdBy;
}

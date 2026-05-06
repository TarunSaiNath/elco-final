package com.elco.dto.session;

import lombok.Data;

@Data
public class CreateSessionTemplateRequest {
    private String name;
    private String description;
    private String agenda;
    private String materials;
    private Integer defaultCapacity;
    private Integer defaultDurationHours;
    private boolean virtual;
    private String defaultLocation;
    private String notes;
}

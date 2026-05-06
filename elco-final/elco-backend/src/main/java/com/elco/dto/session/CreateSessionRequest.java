package com.elco.dto.session;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CreateSessionRequest {

    @NotNull(message = "Course ID is required")
    private Long courseId;

    private Long instructorId;

    /** US08 AC1: optionally create from a template */
    private Long templateId;

    @NotNull(message = "Start date is required")
    @Future(message = "Start date must be in the future")
    private LocalDateTime startDate;

    @NotNull(message = "End date is required")
    private LocalDateTime endDate;

    private String location;
    private boolean virtual = false;
    private String virtualLink;

    @NotNull(message = "Capacity is required")
    @Min(value = 1, message = "Capacity must be at least 1")
    private Integer capacity;

    private String notes;

    /** US08 AC1: agenda (overrides template if provided) */
    private String agenda;

    /** US08 AC1: materials list (overrides template if provided) */
    private String materials;
}

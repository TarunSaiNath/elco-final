package com.elco.dto.course;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
public class CreateCourseRequest {

    @NotBlank(message = "Title is required")
    private String title;

    private String description;

    @NotBlank(message = "Category is required")
    private String category;

    @NotNull(message = "Duration is required")
    @Positive(message = "Duration must be positive")
    private Integer durationHours;

    private BigDecimal cost = BigDecimal.ZERO;
    private boolean mandatory = false;
    private String mandatoryForRoles;
    private String version = "1.0";
    private String thumbnailUrl;
    private String contentUrl;
    private String modality = "SELF_PACED";
    private String level = "BEGINNER";
    private String prerequisites;
    private boolean hasCertification = false;
    private Long instructorId;
    private List<Long> skillIds;

    // ── US07: Deprecation policy ──────────────────────────────────────────
    /** Optional end-of-life date — DeprecationJob auto-archives on this date */
    private LocalDate endOfLifeDate;

    /** Optional change note to attach to the new version snapshot */
    private String changeNote;
}

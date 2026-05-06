package com.elco.dto.learningpath;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class CreateLearningPathRequest {

    @NotBlank(message = "Name is required")
    private String name;

    private String description;
    private String targetRole;
    private Integer estimatedHours;
    private List<Long> courseIds;

    // ── US03: new fields ──────────────────────────────────────────────────
    /**
     * Optional deadline by which enrolled learners should finish this path.
     * Surfaced in the progress bar.
     */
    private LocalDate deadline;
    // ─────────────────────────────────────────────────────────────────────
}

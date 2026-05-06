package com.elco.dto.course;

import com.elco.entity.enums.CourseStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseDTO {

    private Long id;
    private String title;
    private String description;
    private String category;
    private Integer durationHours;
    private CourseStatus status;
    private BigDecimal cost;
    private boolean mandatory;
    private String mandatoryForRoles;
    private String version;
    private String thumbnailUrl;
    private String contentUrl;
    private String modality;
    private String level;
    private String prerequisites;
    private Double rating;
    private int ratingCount;
    private boolean hasCertification;
    private String instructorName;
    private Long instructorId;
    private List<String> skillsTaught;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String createdBy;

    // ── US07: Review workflow ─────────────────────────────────────────────
    /** Notes from the reviewer (shown to curator after approval or rejection) */
    private String reviewNotes;
    /** Username of reviewer who last actioned this course */
    private String reviewedBy;

    // ── US07: Deprecation policy ──────────────────────────────────────────
    /** Date after which the DeprecationJob auto-archives this course */
    private LocalDate endOfLifeDate;

    // ── US07: Version history (populated only on single-course fetch) ──────
    /** Current version counter (from the latest CourseVersion row) */
    private int currentVersionNumber;
}

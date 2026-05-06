package com.elco.dto.course;

import lombok.Data;

@Data
public class CourseSearchRequest {
    private String keyword;
    private String category;
    private Boolean mandatory;

    // ── US01: new search/filter fields ───────────────────────────────────
    /** ILT, VILT, SELF_PACED */
    private String modality;
    /** minimum duration in hours (inclusive) */
    private Integer durationMin;
    /** maximum duration in hours (inclusive) */
    private Integer durationMax;
    /** BEGINNER, INTERMEDIATE, ADVANCED */
    private String level;
    /** filter to courses that grant a certification (hasCertification=true) */
    private Boolean hasCertification;
    // ─────────────────────────────────────────────────────────────────────

    private int page = 0;
    private int size = 20;
    private String sortBy = "title";
    private String sortDir = "asc";
}

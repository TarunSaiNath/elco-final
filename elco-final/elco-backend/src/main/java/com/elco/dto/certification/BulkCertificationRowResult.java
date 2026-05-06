package com.elco.dto.certification;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * US04 – Per-row result in the bulk upload validation report.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkCertificationRowResult {

    /** 1-based row number in the original CSV */
    private int rowNumber;

    /** Raw email value from the CSV */
    private String email;

    /** Raw courseId value from the CSV */
    private String courseId;

    /** Raw issuedDate value from the CSV */
    private String issuedDate;

    /**
     * Outcome for this row:
     *   SUCCESS  – imported successfully
     *   ERROR    – validation failed, not imported
     *   SKIPPED  – cert for this user+course already exists
     */
    private String status;

    /** Certificate number that was saved (null for ERROR / SKIPPED rows) */
    private String certNumber;

    /** All validation error messages for this row (empty on SUCCESS) */
    private List<String> errors;
}

package com.elco.dto.certification;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * US04 – Full validation and import report returned after a bulk upload.
 *
 * Acceptance criterion:
 *   "Bulk upload of historical certifications with validation and error report"
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkCertificationResult {

    /** Total rows in the uploaded file (excluding header) */
    private int totalRows;

    /** Rows that passed validation and were persisted */
    private int successCount;

    /** Rows that failed validation (not persisted) */
    private int errorCount;

    /** Rows skipped because a certification for that user+course already exists */
    private int skippedCount;

    /** Line-by-line detail of every row – both successes and failures */
    private List<BulkCertificationRowResult> rows;

    // ── Convenience summary ───────────────────────────────────────────────
    /** true when every row was imported without errors */
    public boolean isFullSuccess() {
        return errorCount == 0 && totalRows > 0;
    }
}

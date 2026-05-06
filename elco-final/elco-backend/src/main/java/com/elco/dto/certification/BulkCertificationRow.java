package com.elco.dto.certification;

import lombok.Data;

/**
 * US04 – Represents one parsed row from the bulk-upload CSV.
 *
 * Expected CSV columns (header row required):
 *   email, courseId, issuedDate, expiryDate, score, certNumber, issuer, status
 *
 * All fields are Strings so validation can produce human-readable errors
 * per row instead of crashing the entire upload.
 */
@Data
public class BulkCertificationRow {

    /** 1-based row index in the original CSV (header = 0, first data row = 1) */
    private int rowNumber;

    // ── Required fields ───────────────────────────────────────────────────
    /** Employee email – used to look up the User */
    private String email;
    /** Course ID (numeric string) */
    private String courseId;
    /** ISO date yyyy-MM-dd */
    private String issuedDate;

    // ── Optional fields ───────────────────────────────────────────────────
    /** ISO date yyyy-MM-dd – if blank the service defaults to issuedDate + 2 years */
    private String expiryDate;
    /** 0-100 integer – blank is allowed (historical certs may have no score) */
    private String score;
    /** Pre-existing certificate number – if blank one is auto-generated */
    private String certNumber;
    /** Issuing organisation – defaults to "ELCO Learning Platform" */
    private String issuer;
    /** ACTIVE | EXPIRED | REVOKED – defaults to ACTIVE */
    private String status;
}

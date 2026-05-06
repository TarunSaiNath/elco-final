package com.elco.entity.enums;

public enum IncidentType {
    IDENTITY_MISMATCH,        // submitted name / photo doesn't match records
    SUSPICIOUS_BEHAVIOUR,     // rapid answer changes, tab-switching detected
    TIME_EXCEEDED,            // completed after deadline
    COPY_PASTE_DETECTED,      // clipboard event detected
    MULTIPLE_SUBMISSIONS,     // duplicate attempt blocked
    ADMIN_REVIEW              // manually flagged by instructor / admin
}

package com.elco.entity.enums;

public enum AttemptStatus {
    NOT_STARTED,
    IN_PROGRESS,
    SUBMITTED,
    GRADED,
    FLAGGED,      // identity / proctoring incident raised
    INVALIDATED   // result voided by admin after investigation
}

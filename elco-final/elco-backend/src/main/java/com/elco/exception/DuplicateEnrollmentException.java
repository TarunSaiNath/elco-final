package com.elco.exception;

public class DuplicateEnrollmentException extends BusinessException {

    public DuplicateEnrollmentException(Long userId, Long sessionId) {
        super(String.format("User %d is already enrolled or waitlisted in session %d", userId, sessionId));
    }
}

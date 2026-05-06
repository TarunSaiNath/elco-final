package com.elco.exception;

public class InsufficientSeatsException extends BusinessException {

    public InsufficientSeatsException(Long sessionId) {
        super(String.format("No available seats in session %d. You have been added to the waitlist.", sessionId));
    }
}

package com.bcms.exception;

/**
 * Base exception for all BCMS domain exceptions.
 * Later phases extend this class for specific business rule violations
 * (e.g., InvalidStateTransitionException, ResourceNotFoundException).
 *
 * No HTTP coupling here — HTTP status mapping is done in GlobalExceptionHandler.
 * Extends RuntimeException so callers don't need checked exception handling.
 */
public class BcmsException extends RuntimeException {

    public BcmsException(String message) {
        super(message);
    }

    public BcmsException(String message, Throwable cause) {
        super(message, cause);
    }
}

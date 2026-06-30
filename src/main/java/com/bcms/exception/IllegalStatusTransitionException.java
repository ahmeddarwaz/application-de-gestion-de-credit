package com.bcms.exception;

/**
 * Exception thrown when an advisor attempts a status transition that violates
 * the loan request status machine.
 *
 * Mapped to HTTP 422 Unprocessable Entity by a dedicated handler in GlobalExceptionHandler
 * declared BEFORE the BcmsException → 409 catch-all.
 *
 * Phase 4 usage: only EN_ATTENTE → EN_ANALYSE is a valid advisor transition.
 * Any other transition (e.g. directly to VALIDEE) throws this exception (D-08).
 *
 * No HTTP coupling here — HTTP status mapping is in GlobalExceptionHandler.
 */
public class IllegalStatusTransitionException extends BcmsException {

    public IllegalStatusTransitionException(String message) {
        super(message);
    }
}

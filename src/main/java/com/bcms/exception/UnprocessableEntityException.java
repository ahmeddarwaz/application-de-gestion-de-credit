package com.bcms.exception;

/**
 * Exception thrown when a business rule violation makes the request unprocessable.
 *
 * Mapped to HTTP 422 Unprocessable Entity by a dedicated handler in GlobalExceptionHandler
 * declared BEFORE the BcmsException → 409 catch-all.
 *
 * Usage:
 *  - Simulation amount outside LoanType minAmount..maxAmount (D-02, T-04-01)
 *  - Simulation durationMonths exceeding LoanType.maxDurationMonths (D-02, T-04-02)
 *  - Any future 422 business-rule case
 *
 * No HTTP coupling here — HTTP status mapping is in GlobalExceptionHandler.
 */
public class UnprocessableEntityException extends BcmsException {

    public UnprocessableEntityException(String message) {
        super(message);
    }
}

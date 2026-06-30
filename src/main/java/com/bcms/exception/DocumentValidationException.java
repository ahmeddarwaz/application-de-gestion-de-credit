package com.bcms.exception;

/**
 * Exception thrown when an uploaded document fails validation.
 *
 * Mapped to HTTP 400 Bad Request by a dedicated handler in GlobalExceptionHandler
 * declared BEFORE the BcmsException → 409 catch-all.
 *
 * Usage:
 *  - MIME type not in the allowed set {application/pdf, image/jpeg, image/png} (D-11)
 *  - File extension not in {.pdf, .jpg, .jpeg, .png} (D-11)
 *  - File size exceeds 10 MB service-layer check (D-12)
 *  - Missing filename (null getOriginalFilename) — null-safety guard
 *  - Failed to read upload bytes (wraps IOException, D-14 Pitfall 7)
 *
 * Provides a two-arg constructor to wrap checked IOExceptions without losing the cause.
 * No HTTP coupling here — HTTP status mapping is in GlobalExceptionHandler.
 */
public class DocumentValidationException extends BcmsException {

    public DocumentValidationException(String message) {
        super(message);
    }

    public DocumentValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}

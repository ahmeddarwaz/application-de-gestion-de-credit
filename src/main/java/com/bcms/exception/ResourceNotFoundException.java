package com.bcms.exception;

/**
 * Exception thrown when a requested entity cannot be found in the database.
 *
 * Extends BcmsException so it is a RuntimeException and participates in the
 * GlobalExceptionHandler hierarchy. However, unlike BcmsException → 409 Conflict,
 * this subtype is mapped to 404 Not Found by a dedicated handler declared BEFORE
 * the BcmsException catch-all handler (RESEARCH Pitfall 2).
 *
 * Usage: throw new ResourceNotFoundException("Client not found: " + clientId);
 */
public class ResourceNotFoundException extends BcmsException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}

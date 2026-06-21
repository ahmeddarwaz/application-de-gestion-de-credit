package com.bcms.exception;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Global exception handler returning RFC 7807 ProblemDetail for all errors (D-05).
 *
 * Three handlers in Phase 1:
 *  1. MethodArgumentNotValidException → 400 with field-level violations map (D-06, TECH-01)
 *  2. ConstraintViolationException    → 400 (constraint violations at method/param level)
 *  3. Exception                       → 500 with no stack trace in response body (T-03-01, TECH-02)
 *
 * All handlers return ResponseEntity<ProblemDetail> to ensure the HTTP response
 * status line matches the status field in the ProblemDetail body. Without the
 * ResponseEntity wrapper, Spring MVC uses its default status (200 OK) regardless
 * of the ProblemDetail.status field value, silently breaking HTTP status semantics.
 *
 * Domain-specific @ExceptionHandler methods are added in later phases.
 * All imports are jakarta.* (never javax.*).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Handles @Valid / @Validated failures on @RequestBody.
     * Builds a violations map of fieldName → defaultMessage and attaches it to
     * the ProblemDetail via setProperty("violations", ...) (D-06, TECH-01).
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Validation failed");

        Map<String, String> violations = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(fe -> violations.put(fe.getField(), fe.getDefaultMessage()));

        pd.setProperty("violations", violations);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(pd);
    }

    /**
     * Handles @Validated constraint violations at the method parameter level
     * (e.g., @PathVariable, @RequestParam with constraints).
     * Import is jakarta.validation.ConstraintViolationException (never javax).
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraint(ConstraintViolationException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(pd);
    }

    /**
     * Catch-all handler for any unhandled exception.
     * Full stack trace logged server-side; only a safe fixed message returned to the client.
     * This prevents stack traces from leaking internal details to API consumers (T-03-01).
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleGeneric(Exception ex) {
        log.error("Unhandled exception: {}", ex.getMessage(), ex);
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(pd);
    }
}

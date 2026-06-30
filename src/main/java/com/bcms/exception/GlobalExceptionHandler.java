package com.bcms.exception;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Global exception handler returning RFC 7807 ProblemDetail for all errors (D-05).
 *
 * Handlers:
 *  1. ResourceNotFoundException           → 404 Not Found (entity not found)
 *  2. UnprocessableEntityException        → 422 Unprocessable Entity (simulation bounds, Phase 4 D-02)
 *  3. IllegalStatusTransitionException    → 422 Unprocessable Entity (status machine violations, D-08)
 *  4. DocumentValidationException         → 400 Bad Request (MIME/extension/size violations, D-11/D-12)
 *  5. MaxUploadSizeExceededException      → 400 Bad Request (servlet-layer file size guard, D-12)
 *  6. BcmsException                       → 409 Conflict (duplicate email, business rule violations)
 *  7. AccessDeniedException               → 403 Forbidden (method-level @PreAuthorize violations)
 *  8. MethodArgumentNotValidException     → 400 with field-level violations map (D-06, TECH-01)
 *  9. ConstraintViolationException        → 400 (constraint violations at method/param level)
 * 10. Exception                           → 500 with no stack trace in response body (T-03-01, TECH-02)
 *
 * Note on AccessDeniedException (handler #2):
 *   Filter-chain level 403s (no valid auth) are handled by JwtAccessDeniedHandler (D-11).
 *   Method-level 403s from @PreAuthorize("hasRole('CHARGE')") propagate through DispatcherServlet
 *   and reach this handler BEFORE ExceptionTranslationFilter can intercept them (because the
 *   response may already be committed by the time it re-enters the filter chain). This handler
 *   ensures @PreAuthorize violations produce 403 instead of 500 (AUTH-03, TECH-08).
 *
 * All handlers return ResponseEntity<ProblemDetail> to ensure the HTTP response
 * status line matches the status field in the ProblemDetail body. Without the
 * ResponseEntity wrapper, Spring MVC uses its default status (200 OK) regardless
 * of the ProblemDetail.status field value, silently breaking HTTP status semantics.
 *
 * All imports are jakarta.* (never javax.*).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Handles ResourceNotFoundException — entity not found, mapped to 404 Not Found.
     *
     * Declared BEFORE handleBcmsException so Spring MVC resolves this more-specific
     * subtype handler before the BcmsException → 409 catch-all. Without this handler,
     * ResourceNotFoundException would inherit the 409 mapping from its supertype
     * (RESEARCH Pitfall 2). Safe message: authored by the application, not user input.
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(ResourceNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND, ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(pd);
    }

    /**
     * Handles UnprocessableEntityException — simulation bounds violations and general 422 cases.
     *
     * Declared BEFORE handleBcmsException so Spring MVC resolves this more-specific
     * subtype handler before the BcmsException → 409 catch-all.
     *
     * Phase 4 uses: D-02 simulation amount/duration bounds, T-04-01, T-04-02.
     */
    @ExceptionHandler(UnprocessableEntityException.class)
    public ResponseEntity<ProblemDetail> handleUnprocessable(UnprocessableEntityException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(pd);
    }

    /**
     * Handles IllegalStatusTransitionException — loan request status machine violations.
     *
     * Declared BEFORE handleBcmsException so Spring MVC resolves this more-specific
     * subtype handler before the BcmsException → 409 catch-all.
     *
     * Phase 4: only EN_ATTENTE → EN_ANALYSE is a valid advisor transition (D-08).
     * Any other transition throws IllegalStatusTransitionException → 422.
     */
    @ExceptionHandler(IllegalStatusTransitionException.class)
    public ResponseEntity<ProblemDetail> handleIllegalTransition(IllegalStatusTransitionException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(pd);
    }

    /**
     * Handles DocumentValidationException — MIME type, extension, or file size violations.
     *
     * Declared BEFORE handleBcmsException so Spring MVC resolves this more-specific
     * subtype handler before the BcmsException → 409 catch-all.
     *
     * Phase 4: D-11 (MIME + extension check), D-12 (service-layer size check), D-14 (IOException wrap).
     */
    @ExceptionHandler(DocumentValidationException.class)
    public ResponseEntity<ProblemDetail> handleDocumentValidation(DocumentValidationException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(pd);
    }

    /**
     * Handles MaxUploadSizeExceededException — servlet-layer file size guard (D-12).
     *
     * When the multipart request exceeds spring.servlet.multipart.max-file-size (10 MB),
     * Spring Boot's embedded Tomcat throws MaxUploadSizeExceededException before the
     * service-layer check runs. This handler returns 400 with a safe fixed message so
     * clients receive a structured ProblemDetail instead of an HTML error page.
     *
     * Safe message: fixed text authored by the application — no servlet internals echoed
     * back to the caller (T-04-03).
     */
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<ProblemDetail> handleMaxUploadSize(
            org.springframework.web.multipart.MaxUploadSizeExceededException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "File size exceeds the maximum allowed limit (10 MB)");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(pd);
    }

    /**
     * Handles BcmsException — domain business rule violations mapped to 409 Conflict.
     *
     * 409 is used for duplicate-email registration (T-02-15) — the email already exists,
     * which is a resource conflict, not a validation error. Future BcmsException subtypes
     * may override the status in their own handlers.
     *
     * Safe message: BcmsException.getMessage() is authored by the application (not user input).
     */
    @ExceptionHandler(BcmsException.class)
    public ResponseEntity<ProblemDetail> handleBcmsException(BcmsException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(pd);
    }

    /**
     * Handles AccessDeniedException from @PreAuthorize method-level security.
     *
     * When @PreAuthorize("hasRole('CHARGE')") denies a ROLE_CLIENT user, Spring Security
     * throws AccessDeniedException via AOP. This exception propagates through the controller
     * invocation chain to DispatcherServlet's exception resolver, which invokes this handler
     * BEFORE ExceptionTranslationFilter can intercept it (the response may be committed).
     *
     * Returns 403 Forbidden with a safe fixed message — no role or permission details leaked.
     * Mirrors the JwtAccessDeniedHandler ProblemDetail shape for filter-chain 403s (D-11).
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, "Insufficient permissions");
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(pd);
    }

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

package com.bcms.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * RFC 7807 AccessDeniedHandler — produces 403 Forbidden responses for authenticated requests
 * that lack the required role/authority to access a resource.
 *
 * This handler runs OUTSIDE the DispatcherServlet (in the Security filter chain), so it CANNOT
 * use ResponseEntity or @RestControllerAdvice. The ProblemDetail must be serialized and written
 * directly to HttpServletResponse (D-11, RESEARCH Pitfall 2).
 *
 * ObjectMapper is injected via constructor (Spring's configured instance — never new ObjectMapper())
 * so Jackson module registration (JavaTimeModule, etc.) from Spring Boot auto-config is honoured.
 *
 * Mirrors the ProblemDetail shape from GlobalExceptionHandler.java (RFC 7807 format):
 *   { "status": 403, "detail": "Insufficient permissions", "title": "Forbidden" }
 *
 * All imports from jakarta.servlet.* (not javax.servlet.*) per CLAUDE.md constraints.
 */
@Component
public class JwtAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    public JwtAccessDeniedHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Called by Spring Security when an authenticated principal attempts to access a resource
     * for which they do not hold the required authority.
     * Writes a 403 ProblemDetail body directly to the response (D-11).
     *
     * @param request  the incoming HTTP request
     * @param response the HTTP response to write to
     * @param ex       the access-denied exception that triggered this handler
     */
    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException ex) throws IOException {
        // Mirror GlobalExceptionHandler.java ProblemDetail shape (D-11)
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, "Insufficient permissions");
        pd.setTitle("Forbidden");

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/problem+json");
        response.getWriter().write(objectMapper.writeValueAsString(pd));
    }
}

package com.bcms.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * RFC 7807 AuthenticationEntryPoint — produces 401 Unauthorized responses for unauthenticated
 * requests that reach a protected route.
 *
 * This handler runs OUTSIDE the DispatcherServlet (in the Security filter chain), so it CANNOT
 * use ResponseEntity or @RestControllerAdvice. The ProblemDetail must be serialized and written
 * directly to HttpServletResponse (D-11, RESEARCH Pitfall 2).
 *
 * ObjectMapper is injected via constructor (Spring's configured instance — never new ObjectMapper())
 * so Jackson module registration (JavaTimeModule, etc.) from Spring Boot auto-config is honoured.
 *
 * Mirrors the ProblemDetail shape from GlobalExceptionHandler.java (RFC 7807 format):
 *   { "status": 401, "detail": "Authentication required", "title": "Unauthorized" }
 *
 * All imports from jakarta.servlet.* (not javax.servlet.*) per CLAUDE.md constraints.
 */
@Component
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    public JwtAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Called by Spring Security when an unauthenticated request reaches a secured endpoint.
     * Writes a 401 ProblemDetail body directly to the response (D-11).
     *
     * @param request       the incoming HTTP request
     * @param response      the HTTP response to write to
     * @param authException the exception that triggered this entry point
     */
    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        // Mirror GlobalExceptionHandler.java ProblemDetail shape (D-11)
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED, "Authentication required");
        pd.setTitle("Unauthorized");

        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/problem+json");
        response.getWriter().write(objectMapper.writeValueAsString(pd));
    }
}

package com.bcms.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * JWT authentication filter — validates Bearer tokens per request and sets SecurityContextHolder.
 *
 * Runs once per request (OncePerRequestFilter contract). Registered before
 * UsernamePasswordAuthenticationFilter in SecurityConfig (Plan 02).
 *
 * Threat mitigation T-02-04:
 *  - Sets authentication ONLY when validateToken() returns true
 *  - Invalid/absent tokens leave SecurityContext empty so Spring Security's
 *    authorization layer rejects the request (401 via AuthenticationEntryPoint)
 *
 * IMPORTANT: Do NOT return 401 from inside doFilterInternal. This bypasses
 * AuthenticationEntryPoint and produces inconsistent response formats (RESEARCH Anti-Pattern).
 * Instead, let the chain proceed — Spring Security invokes AuthenticationEntryPoint on the
 * next protected route match.
 *
 * Constructor injection is used (no @Autowired field) to avoid the circular
 * dependency risk described in RESEARCH Pitfall 4.
 *
 * All imports are jakarta.servlet.* (not javax.servlet.*) per CLAUDE.md constraints.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final UtilisateurDetailsService userDetailsService;

    public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider,
                                   UtilisateurDetailsService userDetailsService) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.userDetailsService = userDetailsService;
    }

    /**
     * Per-request JWT authentication logic:
     *
     * 1. No Authorization header or not starting with "Bearer " → pass through (no auth set).
     *    Spring Security handles authorization denial at the route matcher level.
     *
     * 2. Valid Bearer token → extract email, load UserDetails, set SecurityContextHolder.
     *    Subsequent Spring Security processing finds an authenticated principal.
     *
     * 3. Invalid/expired/tampered Bearer token → pass through (no auth set).
     *    Do NOT send 401 here — let AuthenticationEntryPoint produce the RFC 7807 response.
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain)
            throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        // No Authorization header or not a Bearer token — pass through without authentication
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }

        // Extract the token string (after "Bearer ")
        String token = authHeader.substring(7);

        if (jwtTokenProvider.validateToken(token)) {
            String email = jwtTokenProvider.extractEmail(token);
            UserDetails userDetails = userDetailsService.loadUserByUsername(email);

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            userDetails, null, userDetails.getAuthorities());
            authentication.setDetails(
                    new WebAuthenticationDetailsSource().buildDetails(request));

            // Populate SecurityContext — Spring Security authorization picks this up
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }
        // Whether token is valid or not, always continue the filter chain.
        // If invalid, SecurityContext is empty → Spring Security invokes AuthenticationEntryPoint.
        chain.doFilter(request, response);
    }
}

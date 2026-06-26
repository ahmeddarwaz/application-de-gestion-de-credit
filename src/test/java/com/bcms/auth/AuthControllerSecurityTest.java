package com.bcms.auth;

import com.bcms.config.PasswordConfig;
import com.bcms.security.JwtAccessDeniedHandler;
import com.bcms.security.JwtAuthenticationEntryPoint;
import com.bcms.security.JwtAuthenticationFilter;
import com.bcms.security.JwtTokenProvider;
import com.bcms.security.SecurityConfig;
import com.bcms.security.UtilisateurDetailsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Spring Security slice test for AuthController — AUTH-03, TECH-08.
 *
 * Verifies:
 *  1. Unauthenticated request to a protected path returns 401 application/problem+json (D-11)
 *  2. ROLE_CLIENT user on a CHARGE-only endpoint returns 403 application/problem+json (D-11)
 *
 * Uses @WebMvcTest slice:
 *  - AuthController: provides POST /api/v1/auth/login and /register (public)
 *  - ChargeOnlyProbeController: test-only controller in src/test/java with
 *    @PreAuthorize("hasRole('CHARGE')") on GET /api/v1/test-probe/charge-only
 *
 * Why import the real JwtAuthenticationFilter (not @MockitoBean):
 *   Mocking JwtAuthenticationFilter causes its doFilter() to do nothing (Mockito void default),
 *   swallowing requests and bypassing Spring Security's authorization entirely (every request
 *   returns 200). The real filter is imported so it correctly calls chain.doFilter().
 *   JwtTokenProvider.validateToken() returns false by default (Mockito boolean default) so
 *   the real filter never sets auth in the SecurityContext.
 *
 * @WithMockUser populates the SecurityContext BEFORE the filter chain runs. Since
 * JwtTokenProvider.validateToken() returns false (Mockito default), JwtAuthenticationFilter
 * leaves the @WithMockUser context intact — enabling the 403 scenario.
 *
 * spring-security-test is explicitly declared in pom.xml (test scope).
 */
@WebMvcTest(controllers = {AuthController.class, ChargeOnlyProbeController.class})
@Import({SecurityConfig.class, PasswordConfig.class,
         JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class,
         JwtAuthenticationFilter.class})
class AuthControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    /**
     * Mock JwtTokenProvider — validateToken() returns false (Mockito boolean default).
     * This ensures JwtAuthenticationFilter never overwrites the SecurityContext,
     * preserving @WithMockUser auth for the 403 test (AUTH-03, TECH-08).
     */
    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private UtilisateurDetailsService utilisateurDetailsService;

    // ────────────────────────────────────────────────────────────────────────
    // Test 1: No Authorization header → 401 application/problem+json (AUTH-03)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void request_withoutToken_returns401() throws Exception {
        // No Authorization header → real JwtAuthenticationFilter passes through
        // (no "Bearer " prefix) → SecurityContext empty → anyRequest().authenticated() denies
        // → JwtAuthenticationEntryPoint writes 401 application/problem+json (D-11)
        mockMvc.perform(get("/api/v1/test-probe/charge-only"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.parseMediaType("application/problem+json")));
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 2: ROLE_CLIENT on CHARGE-only endpoint → 403 application/problem+json
    //         (AUTH-03, TECH-08)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "CLIENT")
    void clientToken_onChargeEndpoint_returns403() throws Exception {
        // @WithMockUser(roles="CLIENT") sets ROLE_CLIENT in SecurityContext before filter chain
        // JwtAuthenticationFilter: no "Bearer " header → passes through (leaves WithMockUser auth)
        // GET /api/v1/test-probe/charge-only has @PreAuthorize("hasRole('CHARGE')")
        // @EnableMethodSecurity evaluates: ROLE_CLIENT != ROLE_CHARGE → AccessDeniedException
        // GlobalExceptionHandler.handleAccessDenied() produces 403 with application/problem+json
        // (AccessDeniedException from @PreAuthorize propagates via DispatcherServlet before
        //  ExceptionTranslationFilter can intercept it — handled at @ControllerAdvice level)
        mockMvc.perform(get("/api/v1/test-probe/charge-only"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.parseMediaType("application/problem+json")));
    }
}

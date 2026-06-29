package com.bcms;

import com.bcms.admin.AdminController;
import com.bcms.admin.AdminService;
import com.bcms.advisor.AdvisorController;
import com.bcms.advisor.AdvisorService;
import com.bcms.client.ClientController;
import com.bcms.client.ClientService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Spring Security slice test for all Phase 3 endpoint families (TECH-08).
 *
 * Verifies RBAC across ClientController, AdvisorController, and AdminController:
 *  1. No token on advisor endpoint → 401
 *  2. ROLE_CLIENT on advisor endpoint → 403
 *  3. ROLE_CHARGE on admin endpoint → 403
 *  4. ROLE_CLIENT on admin PUT endpoint → 403
 *
 * Uses @WebMvcTest slice:
 *  - ClientController: provides /api/v1/clients/**  (ROLE_CLIENT-gated)
 *  - AdvisorController: provides /api/v1/advisor/** (ROLE_CHARGE-gated)
 *  - AdminController: provides /api/v1/admin/**    (ROLE_ADMIN-gated)
 *
 * Why import the real JwtAuthenticationFilter (not @MockitoBean):
 *   Mocking JwtAuthenticationFilter causes doFilter() to do nothing (Mockito void default),
 *   swallowing requests and bypassing Spring Security's authorization entirely (every request
 *   returns 200). The real filter is imported so it correctly calls chain.doFilter().
 *   JwtTokenProvider.validateToken() returns false (Mockito boolean default) so the real
 *   filter never sets auth in the SecurityContext — preserving @WithMockUser context.
 *
 * @WithMockUser populates the SecurityContext BEFORE the filter chain runs.
 * Since JwtTokenProvider.validateToken() returns false (Mockito default),
 * JwtAuthenticationFilter leaves the @WithMockUser context intact — enabling 403 tests.
 *
 * spring-security-test is in pom.xml (test scope).
 */
@WebMvcTest(controllers = {ClientController.class, AdvisorController.class, AdminController.class})
@Import({SecurityConfig.class, PasswordConfig.class,
         JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class,
         JwtAuthenticationFilter.class})
class ProfileSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ClientService clientService;

    @MockitoBean
    private AdvisorService advisorService;

    @MockitoBean
    private AdminService adminService;

    /**
     * Mock JwtTokenProvider — validateToken() returns false (Mockito boolean default).
     * This ensures JwtAuthenticationFilter never overwrites the SecurityContext,
     * preserving @WithMockUser auth for the 403 tests.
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
        mockMvc.perform(get("/api/v1/advisor/clients"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("application/problem+json")));
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 2: ROLE_CLIENT on /advisor/** → 403 (T-03-06, TECH-08)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "CLIENT")
    void clientToken_onAdvisorEndpoint_returns403() throws Exception {
        // @WithMockUser(roles="CLIENT") sets ROLE_CLIENT in SecurityContext before filter chain
        // GET /api/v1/advisor/clients has @PreAuthorize("hasRole('CHARGE')")
        // @EnableMethodSecurity evaluates: ROLE_CLIENT != ROLE_CHARGE → AccessDeniedException → 403
        mockMvc.perform(get("/api/v1/advisor/clients"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("application/problem+json")));
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 3: ROLE_CHARGE on /admin/** → 403 (T-03-07, TECH-08)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "CHARGE")
    void advisorToken_onAdminEndpoint_returns403() throws Exception {
        // @WithMockUser(roles="CHARGE") sets ROLE_CHARGE in SecurityContext before filter chain.
        // POST /api/v1/admin/advisors has @PreAuthorize("hasRole('ADMIN')").
        // @Valid body validation runs before AOP @PreAuthorize in Spring MVC — send a valid body
        // so validation passes, then the role check fires: ROLE_CHARGE != ROLE_ADMIN → 403.
        String validBody = "{\"email\":\"new.advisor@bank.com\",\"password\":\"Password123\","
                + "\"matricule\":\"ADV-001\",\"department\":\"Loans\"}";
        mockMvc.perform(post("/api/v1/admin/advisors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isForbidden());
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 4: ROLE_CLIENT on /admin/** (PUT) → 403 (T-03-07, TECH-08)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "CLIENT")
    void clientToken_onAdminEndpoint_returns403() throws Exception {
        // PUT /api/v1/admin/clients/1/assign/2 has @PreAuthorize("hasRole('ADMIN')")
        // @EnableMethodSecurity evaluates: ROLE_CLIENT != ROLE_ADMIN → AccessDeniedException → 403
        mockMvc.perform(put("/api/v1/admin/clients/1/assign/2"))
                .andExpect(status().isForbidden());
    }
}

package com.bcms;

import com.bcms.config.PasswordConfig;
import com.bcms.credit.DemandeCreditController;
import com.bcms.credit.DemandeCreditService;
import com.bcms.document.DocumentController;
import com.bcms.document.DocumentService;
import com.bcms.loantype.LoanTypeController;
import com.bcms.loantype.LoanTypeService;
import com.bcms.security.JwtAccessDeniedHandler;
import com.bcms.security.JwtAuthenticationEntryPoint;
import com.bcms.security.JwtAuthenticationFilter;
import com.bcms.security.JwtTokenProvider;
import com.bcms.security.SecurityConfig;
import com.bcms.security.UtilisateurDetailsService;
import com.bcms.simulation.SimulationController;
import com.bcms.simulation.SimulationService;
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
 * Spring Security slice test for all Phase 4 endpoint families (TECH-08).
 *
 * Verifies RBAC across LoanTypeController, SimulationController, DemandeCreditController,
 * and DocumentController:
 *  1. No token on client-gated endpoint → 401 application/problem+json
 *  2. ROLE_CLIENT on advisor requests endpoint → 403
 *  3. ROLE_CLIENT on advisor document download endpoint → 403
 *
 * Uses @WebMvcTest slice:
 *  - LoanTypeController:      GET /api/v1/loan-types (no role restriction — any authenticated)
 *  - SimulationController:    POST /api/v1/simulation (no role restriction — any authenticated)
 *  - DemandeCreditController: /api/v1/requests/** (ROLE_CLIENT) + /api/v1/advisor/requests/** (ROLE_CHARGE)
 *  - DocumentController:      /api/v1/requests/{id}/documents (ROLE_CLIENT)
 *                             /api/v1/advisor/requests/{id}/documents (ROLE_CHARGE)
 *                             /api/v1/advisor/documents/{id} (ROLE_CHARGE)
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
@WebMvcTest(controllers = {LoanTypeController.class, SimulationController.class,
                            DemandeCreditController.class, DocumentController.class})
@Import({SecurityConfig.class, PasswordConfig.class,
         JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class,
         JwtAuthenticationFilter.class})
class Phase4SecurityTest {

    @Autowired
    private MockMvc mockMvc;

    // ─── Phase 4 services (one @MockitoBean per controller dependency) ────────

    /** LoanTypeController injects LoanTypeService (not repository — layered architecture). */
    @MockitoBean
    private LoanTypeService loanTypeService;

    @MockitoBean
    private SimulationService simulationService;

    @MockitoBean
    private DemandeCreditService demandeCreditService;

    @MockitoBean
    private DocumentService documentService;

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
    // Test 1: No Authorization header → 401 application/problem+json (AUTH-03, TECH-08)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void noToken_onClientRequests_returns401() throws Exception {
        // No Authorization header → real JwtAuthenticationFilter passes through
        // (no "Bearer " prefix) → SecurityContext empty → anyRequest().authenticated() denies
        // → JwtAuthenticationEntryPoint writes 401 application/problem+json
        mockMvc.perform(get("/api/v1/requests"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("application/problem+json")));
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 2: ROLE_CLIENT on /advisor/requests → 403 (T-04-SC, TECH-08)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "CLIENT")
    void clientToken_onAdvisorRequests_returns403() throws Exception {
        // @WithMockUser(roles="CLIENT") sets ROLE_CLIENT in SecurityContext before filter chain
        // GET /api/v1/advisor/requests has @PreAuthorize("hasRole('CHARGE')")
        // @EnableMethodSecurity evaluates: ROLE_CLIENT != ROLE_CHARGE → AccessDeniedException → 403
        mockMvc.perform(get("/api/v1/advisor/requests"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("application/problem+json")));
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 3: ROLE_CLIENT on /advisor/documents/{id} → 403 (T-04-10, TECH-08)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "CLIENT")
    void clientToken_onAdvisorDocuments_returns403() throws Exception {
        // @WithMockUser(roles="CLIENT") sets ROLE_CLIENT in SecurityContext before filter chain
        // GET /api/v1/advisor/documents/1 has @PreAuthorize("hasRole('CHARGE')")
        // @EnableMethodSecurity evaluates: ROLE_CLIENT != ROLE_CHARGE → AccessDeniedException → 403
        mockMvc.perform(get("/api/v1/advisor/documents/1"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("application/problem+json")));
    }
}

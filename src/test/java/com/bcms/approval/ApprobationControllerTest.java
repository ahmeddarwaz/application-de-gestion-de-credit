package com.bcms.approval;

import com.bcms.config.PasswordConfig;
import com.bcms.credit.DemandeCreditService;
import com.bcms.credit.dto.DemandeCreditResponse;
import com.bcms.entity.ChargeClientele;
import com.bcms.entity.DemandeCredit;
import com.bcms.entity.Role;
import com.bcms.exception.UnprocessableEntityException;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Spring MVC slice test proving the real HTTP status contract for POST /reject (APPROBATION-03).
 *
 * This is the RED half of the gap-closure TDD cycle (05-04-PLAN.md Task 1): before Task 2 removes
 * the mandatory-presence Bean Validation annotation from RejectRequest.reason, a blank/absent
 * reason is intercepted by Spring's @Valid resolution and returns 400 — never reaching the
 * controller body or the service-layer 422 guard. These assertions are expected to FAIL against
 * the current code and turn green only after Task 2.
 *
 * Mirrors the @WebMvcTest + @Import(SecurityConfig, PasswordConfig, JwtAuthenticationEntryPoint,
 * JwtAccessDeniedHandler, JwtAuthenticationFilter) + @MockitoBean pattern established by
 * Phase4SecurityTest / AuthControllerSecurityTest: the real JwtAuthenticationFilter is imported
 * (mocking it would swallow every request via a no-op doFilter()), while JwtTokenProvider and
 * UtilisateurDetailsService are mocked so the filter stays inert and the injected principal
 * (set via the user(...) request post-processor) survives into the SecurityContext.
 *
 * CSRF is disabled in SecurityConfig, so no csrf() post-processor is needed on these POSTs.
 *
 * All imports are jakarta.* / Spring, never javax.*.
 */
@WebMvcTest(controllers = ApprobationController.class)
@Import({SecurityConfig.class, PasswordConfig.class,
         JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class,
         JwtAuthenticationFilter.class})
class ApprobationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DemandeCreditService demandeCreditService;

    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private UtilisateurDetailsService utilisateurDetailsService;

    /**
     * Builds the ROLE_CHARGE advisor principal used to authenticate every request in this test
     * via the user(...) request post-processor — this both sets the ChargeClientele instance as
     * the @AuthenticationPrincipal (so advisor.getId() resolves non-null) and carries the
     * ROLE_CHARGE authority (so @PreAuthorize("hasRole('CHARGE')") passes).
     */
    private ChargeClientele buildAdvisor() {
        ChargeClientele advisor = new ChargeClientele();
        advisor.setId(7L);
        advisor.setEmail("advisor@bcms.test");
        advisor.setPassword("x");
        advisor.setRole(Role.ROLE_CHARGE);
        return advisor;
    }

    // ────────────────────────────────────────────────────────────────────────
    // Blank / absent reason → 422 (currently FAILS: real code returns 400)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void reject_blankReason_returns422() throws Exception {
        ChargeClientele advisor = buildAdvisor();

        given(demandeCreditService.changeStatus(
                anyLong(), anyLong(), eq(DemandeCredit.Status.REFUSEE),
                argThat(reason -> reason == null || ((String) reason).isBlank())))
                .willThrow(new UnprocessableEntityException("Rejection reason is mandatory"));

        mockMvc.perform(post("/api/v1/loan-requests/1/reject")
                        .with(user(advisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("application/problem+json")));
    }

    @Test
    void reject_missingReasonField_returns422() throws Exception {
        ChargeClientele advisor = buildAdvisor();

        given(demandeCreditService.changeStatus(
                anyLong(), anyLong(), eq(DemandeCredit.Status.REFUSEE),
                argThat(reason -> reason == null || ((String) reason).isBlank())))
                .willThrow(new UnprocessableEntityException("Rejection reason is mandatory"));

        mockMvc.perform(post("/api/v1/loan-requests/1/reject")
                        .with(user(advisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("application/problem+json")));
    }

    // ────────────────────────────────────────────────────────────────────────
    // Valid reason → 200, REFUSEE transition (unchanged happy path)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void reject_validReason_returns200() throws Exception {
        ChargeClientele advisor = buildAdvisor();

        DemandeCreditResponse response = DemandeCreditResponse.builder()
                .id(1L)
                .status(DemandeCredit.Status.REFUSEE)
                .build();

        given(demandeCreditService.changeStatus(
                anyLong(), anyLong(), eq(DemandeCredit.Status.REFUSEE), eq("Revenu insuffisant")))
                .willReturn(response);

        mockMvc.perform(post("/api/v1/loan-requests/1/reject")
                        .with(user(advisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Revenu insuffisant\"}"))
                .andExpect(status().isOk());
    }
}

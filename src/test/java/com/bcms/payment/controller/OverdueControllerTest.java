package com.bcms.payment.controller;

import com.bcms.config.PasswordConfig;
import com.bcms.entity.ChargeClientele;
import com.bcms.entity.Client;
import com.bcms.entity.Role;
import com.bcms.payment.service.OverdueDetectionService;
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

import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = OverdueController.class)
@Import({SecurityConfig.class, PasswordConfig.class,
         JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class,
         JwtAuthenticationFilter.class})
class OverdueControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OverdueDetectionService overdueDetectionService;

    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private UtilisateurDetailsService utilisateurDetailsService;

    private ChargeClientele buildAdvisor() {
        ChargeClientele advisor = new ChargeClientele();
        advisor.setId(7L);
        advisor.setEmail("advisor@bcms.test");
        advisor.setPassword("x");
        advisor.setRole(Role.ROLE_CHARGE);
        return advisor;
    }

    private Client buildClient() {
        Client client = new Client();
        client.setId(42L);
        client.setEmail("client@bcms.test");
        client.setPassword("x");
        client.setRole(Role.ROLE_CLIENT);
        return client;
    }

    @Test
    void triggerOverdueCheck_advisorRole_returns200() throws Exception {
        ChargeClientele advisor = buildAdvisor();
        given(overdueDetectionService.detectAndFlagOverdueInstallments()).willReturn(4);

        mockMvc.perform(post("/api/v1/overdue/trigger-check")
                        .with(user(advisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.flaggedCount").value(4))
                .andExpect(jsonPath("$.message").value("Overdue check executed successfully"))
                .andExpect(jsonPath("$.executionTimestamp").exists());
    }

    @Test
    void triggerOverdueCheck_clientRole_returns403() throws Exception {
        Client client = buildClient();

        mockMvc.perform(post("/api/v1/overdue/trigger-check")
                        .with(user(client)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("application/problem+json")));
    }

    @Test
    void triggerOverdueCheck_unauthenticated_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/overdue/trigger-check"))
                .andExpect(status().isUnauthorized());
    }
}

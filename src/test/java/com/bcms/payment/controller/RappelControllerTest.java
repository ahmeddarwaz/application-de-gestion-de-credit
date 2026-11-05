package com.bcms.payment.controller;

import com.bcms.config.PasswordConfig;
import com.bcms.entity.ChargeClientele;
import com.bcms.entity.Client;
import com.bcms.entity.Role;
import com.bcms.payment.dto.CreateReminderRequest;
import com.bcms.payment.dto.OverdueInstallmentResponse;
import com.bcms.payment.dto.ReminderResponse;
import com.bcms.payment.service.RappelService;
import com.bcms.security.JwtAccessDeniedHandler;
import com.bcms.security.JwtAuthenticationEntryPoint;
import com.bcms.security.JwtAuthenticationFilter;
import com.bcms.security.JwtTokenProvider;
import com.bcms.security.SecurityConfig;
import com.bcms.security.UtilisateurDetailsService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RappelController.class)
@Import({SecurityConfig.class, PasswordConfig.class,
         JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class,
         JwtAuthenticationFilter.class})
class RappelControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private RappelService rappelService;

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
    void getAdvisorOverdue_advisorRole_returns200() throws Exception {
        ChargeClientele advisor = buildAdvisor();

        OverdueInstallmentResponse item = OverdueInstallmentResponse.builder()
                .installmentId(1001L)
                .creditId(100L)
                .clientId(42L)
                .clientName("Karim Benali")
                .clientEmail("karim.benali@bcms.test")
                .sequenceNumber(1)
                .dueDate(OffsetDateTime.of(2026, 10, 1, 12, 0, 0, 0, ZoneOffset.UTC))
                .totalPayment(new BigDecimal("25000.00"))
                .daysOverdue(15L)
                .reminders(List.of(
                        ReminderResponse.builder()
                                .id(50L)
                                .installmentId(1001L)
                                .note("First reminder call")
                                .advisorId(7L)
                                .advisorName("advisor@bcms.test")
                                .createdAt(OffsetDateTime.of(2026, 10, 5, 9, 30, 0, 0, ZoneOffset.UTC))
                                .build()
                ))
                .build();

        given(rappelService.getAdvisorOverdueInstallments(eq(7L), any(), any(), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(item)));

        mockMvc.perform(get("/api/v1/advisor/overdue")
                        .with(user(advisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].installmentId").value(1001L))
                .andExpect(jsonPath("$.content[0].creditId").value(100L))
                .andExpect(jsonPath("$.content[0].clientId").value(42L))
                .andExpect(jsonPath("$.content[0].clientName").value("Karim Benali"))
                .andExpect(jsonPath("$.content[0].clientEmail").value("karim.benali@bcms.test"))
                .andExpect(jsonPath("$.content[0].daysOverdue").value(15L))
                .andExpect(jsonPath("$.content[0].reminders[0].note").value("First reminder call"));
    }

    @Test
    void getAdvisorOverdue_clientRole_returns403() throws Exception {
        Client client = buildClient();

        mockMvc.perform(get("/api/v1/advisor/overdue")
                        .with(user(client)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("application/problem+json")));
    }

    @Test
    void getAdvisorOverdue_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/advisor/overdue"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createReminder_validRequest_returns200() throws Exception {
        ChargeClientele advisor = buildAdvisor();

        CreateReminderRequest request = new CreateReminderRequest();
        request.setNote("Called client regarding delayed installment.");

        ReminderResponse response = ReminderResponse.builder()
                .id(99L)
                .installmentId(1001L)
                .note("Called client regarding delayed installment.")
                .advisorId(7L)
                .advisorName("advisor@bcms.test")
                .createdAt(OffsetDateTime.of(2026, 11, 5, 14, 0, 0, 0, ZoneOffset.UTC))
                .build();

        given(rappelService.createReminder(eq(7L), eq(1001L), any(CreateReminderRequest.class)))
                .willReturn(response);

        mockMvc.perform(post("/api/v1/overdue/1001/reminders")
                        .with(user(advisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(99L))
                .andExpect(jsonPath("$.installmentId").value(1001L))
                .andExpect(jsonPath("$.note").value("Called client regarding delayed installment."))
                .andExpect(jsonPath("$.advisorId").value(7L));
    }

    @Test
    void createReminder_blankNote_returns400() throws Exception {
        ChargeClientele advisor = buildAdvisor();

        CreateReminderRequest request = new CreateReminderRequest();
        request.setNote("   ");

        mockMvc.perform(post("/api/v1/overdue/1001/reminders")
                        .with(user(advisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("application/problem+json")));
    }
}

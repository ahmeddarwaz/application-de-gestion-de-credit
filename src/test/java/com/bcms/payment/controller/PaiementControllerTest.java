package com.bcms.payment.controller;

import com.bcms.config.PasswordConfig;
import com.bcms.entity.ChargeClientele;
import com.bcms.entity.Client;
import com.bcms.entity.Role;
import com.bcms.exception.UnprocessableEntityException;
import com.bcms.payment.dto.PaymentRegistrationRequest;
import com.bcms.payment.dto.PaymentResponse;
import com.bcms.payment.service.PaiementService;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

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

@WebMvcTest(controllers = PaiementController.class)
@Import({SecurityConfig.class, PasswordConfig.class,
         JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class,
         JwtAuthenticationFilter.class})
class PaiementControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private PaiementService paiementService;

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
    void registerPayment_advisorRole_returns200() throws Exception {
        ChargeClientele advisor = buildAdvisor();

        PaymentRegistrationRequest request = new PaymentRegistrationRequest();
        request.setInstallmentId(10L);
        request.setAmount(new BigDecimal("15000.00"));
        request.setPaymentMethod("VIREMENT");

        PaymentResponse response = PaymentResponse.builder()
                .id(1L)
                .installmentId(10L)
                .sequenceNumber(1)
                .creditId(100L)
                .amount(new BigDecimal("15000.00"))
                .paymentDate(OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC))
                .paymentMethod("VIREMENT")
                .advisorId(7L)
                .advisorName("advisor@bcms.test")
                .build();

        given(paiementService.registerPayment(eq(7L), any(PaymentRegistrationRequest.class)))
                .willReturn(response);

        mockMvc.perform(post("/api/v1/payments/register")
                        .with(user(advisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.installmentId").value(10L))
                .andExpect(jsonPath("$.amount").value(15000.00))
                .andExpect(jsonPath("$.paymentMethod").value("VIREMENT"))
                .andExpect(jsonPath("$.advisorId").value(7L));
    }

    @Test
    void registerPayment_alreadyPaid_returns422() throws Exception {
        ChargeClientele advisor = buildAdvisor();

        PaymentRegistrationRequest request = new PaymentRegistrationRequest();
        request.setInstallmentId(10L);
        request.setAmount(new BigDecimal("15000.00"));
        request.setPaymentMethod("VIREMENT");

        given(paiementService.registerPayment(eq(7L), any(PaymentRegistrationRequest.class)))
                .willThrow(new UnprocessableEntityException("Cette échéance est déjà payée"));

        mockMvc.perform(post("/api/v1/payments/register")
                        .with(user(advisor))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("application/problem+json")))
                .andExpect(jsonPath("$.detail").value("Cette échéance est déjà payée"));
    }

    @Test
    void registerPayment_clientRole_returns403() throws Exception {
        Client client = buildClient();

        PaymentRegistrationRequest request = new PaymentRegistrationRequest();
        request.setInstallmentId(10L);
        request.setAmount(new BigDecimal("15000.00"));
        request.setPaymentMethod("VIREMENT");

        mockMvc.perform(post("/api/v1/payments/register")
                        .with(user(client))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("application/problem+json")));
    }

    @Test
    void getMyPayments_clientRole_returns200() throws Exception {
        Client client = buildClient();

        PaymentResponse response = PaymentResponse.builder()
                .id(1L)
                .installmentId(10L)
                .sequenceNumber(1)
                .creditId(100L)
                .amount(new BigDecimal("15000.00"))
                .paymentDate(OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC))
                .paymentMethod("VIREMENT")
                .advisorId(7L)
                .advisorName("advisor@bcms.test")
                .build();

        given(paiementService.getMyPayments(eq(42L), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(response)));

        mockMvc.perform(get("/api/v1/payments/my-payments")
                        .with(user(client)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1L))
                .andExpect(jsonPath("$.content[0].installmentId").value(10L))
                .andExpect(jsonPath("$.content[0].amount").value(15000.00))
                .andExpect(jsonPath("$.content[0].paymentMethod").value("VIREMENT"));
    }

    @Test
    void getMyPayments_advisorRole_returns403() throws Exception {
        ChargeClientele advisor = buildAdvisor();

        mockMvc.perform(get("/api/v1/payments/my-payments")
                        .with(user(advisor)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.parseMediaType("application/problem+json")));
    }

    @Test
    void getMyPayments_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/payments/my-payments"))
                .andExpect(status().isUnauthorized());
    }
}

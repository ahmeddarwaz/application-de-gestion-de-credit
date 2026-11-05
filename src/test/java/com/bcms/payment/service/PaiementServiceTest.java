package com.bcms.payment.service;

import com.bcms.advisor.ChargeClienteleRepository;
import com.bcms.credit.NotificationRepository;
import com.bcms.entity.ChargeClientele;
import com.bcms.entity.Client;
import com.bcms.entity.Credit;
import com.bcms.entity.DemandeCredit;
import com.bcms.entity.Echeance;
import com.bcms.entity.Echeancier;
import com.bcms.entity.Notification;
import com.bcms.entity.Paiement;
import com.bcms.exception.ResourceNotFoundException;
import com.bcms.exception.UnprocessableEntityException;
import com.bcms.payment.dto.PaymentRegistrationRequest;
import com.bcms.payment.dto.PaymentResponse;
import com.bcms.payment.mapper.PaiementMapper;
import com.bcms.payment.repository.PaiementRepository;
import com.bcms.repayment.EcheanceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaiementServiceTest {

    @Mock private PaiementRepository paiementRepository;
    @Mock private EcheanceRepository echeanceRepository;
    @Mock private ChargeClienteleRepository chargeClienteleRepository;
    @Mock private NotificationRepository notificationRepository;
    @Mock private PaiementMapper paiementMapper;

    @InjectMocks private PaiementService paiementService;

    private Echeance buildTestEcheance(Echeance.Status status, BigDecimal totalPayment) {
        ChargeClientele advisor = new ChargeClientele();
        advisor.setId(7L);
        advisor.setEmail("advisor@bcms.test");

        Client client = new Client();
        client.setId(42L);
        client.setEmail("client@bcms.test");
        client.setChargeClientele(advisor);

        DemandeCredit dc = new DemandeCredit();
        dc.setId(200L);
        dc.setClient(client);

        Credit credit = new Credit();
        credit.setId(100L);
        credit.setDemandeCredit(dc);

        Echeancier echeancier = new Echeancier();
        echeancier.setId(50L);
        echeancier.setCredit(credit);

        Echeance echeance = new Echeance();
        echeance.setId(10L);
        echeance.setSequenceNumber(1);
        echeance.setStatus(status);
        echeance.setTotalPayment(totalPayment);
        echeance.setDueDate(OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC));
        echeance.setEcheancier(echeancier);

        return echeance;
    }

    @Test
    void registerPayment_validInstallment_transitionsToPayee_persistsPaiementAndNotification() {
        Long advisorId = 7L;
        Echeance echeance = buildTestEcheance(Echeance.Status.EN_ATTENTE, new BigDecimal("15000.00"));

        PaymentRegistrationRequest request = new PaymentRegistrationRequest();
        request.setInstallmentId(10L);
        request.setAmount(new BigDecimal("15000.00"));
        request.setPaymentMethod("VIREMENT");

        ChargeClientele advisor = echeance.getEcheancier().getCredit().getDemandeCredit().getClient().getChargeClientele();

        when(echeanceRepository.findByIdAndAdvisorIdWithLock(10L, advisorId)).thenReturn(Optional.of(echeance));
        when(chargeClienteleRepository.getReferenceById(advisorId)).thenReturn(advisor);
        when(paiementRepository.save(any(Paiement.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PaymentResponse mockResponse = PaymentResponse.builder()
                .id(1L)
                .installmentId(10L)
                .sequenceNumber(1)
                .creditId(100L)
                .amount(new BigDecimal("15000.00"))
                .paymentMethod("VIREMENT")
                .advisorId(7L)
                .build();
        when(paiementMapper.toResponse(any(Paiement.class))).thenReturn(mockResponse);

        PaymentResponse response = paiementService.registerPayment(advisorId, request);

        assertThat(response).isNotNull();
        assertThat(echeance.getStatus()).isEqualTo(Echeance.Status.PAYEE);

        ArgumentCaptor<Paiement> paiementCaptor = ArgumentCaptor.forClass(Paiement.class);
        verify(paiementRepository).save(paiementCaptor.capture());
        Paiement savedPayment = paiementCaptor.getValue();
        assertThat(savedPayment.getAmount()).isEqualByComparingTo(new BigDecimal("15000.00"));
        assertThat(savedPayment.getPaymentMethod()).isEqualTo("VIREMENT");
        assertThat(savedPayment.getEcheance()).isEqualTo(echeance);
        assertThat(savedPayment.getChargeClientele()).isEqualTo(advisor);
        assertThat(savedPayment.getPaymentDate()).isNotNull();

        ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(notifCaptor.capture());
        Notification savedNotif = notifCaptor.getValue();
        assertThat(savedNotif.getRecipient()).isEqualTo(echeance.getEcheancier().getCredit().getDemandeCredit().getClient());
        assertThat(savedNotif.getType()).isEqualTo("PAYMENT");
        assertThat(savedNotif.isRead()).isFalse();
        assertThat(savedNotif.getMessage()).contains("15000.00 DZD", "N°1", "#100");
    }

    @Test
    void registerPayment_alreadyPaid_throws422() {
        Long advisorId = 7L;
        Echeance echeance = buildTestEcheance(Echeance.Status.PAYEE, new BigDecimal("15000.00"));

        PaymentRegistrationRequest request = new PaymentRegistrationRequest();
        request.setInstallmentId(10L);
        request.setAmount(new BigDecimal("15000.00"));
        request.setPaymentMethod("VIREMENT");

        when(echeanceRepository.findByIdAndAdvisorIdWithLock(10L, advisorId)).thenReturn(Optional.of(echeance));

        assertThatThrownBy(() -> paiementService.registerPayment(advisorId, request))
                .isInstanceOf(UnprocessableEntityException.class)
                .hasMessage("Cette échéance est déjà payée");

        verify(paiementRepository, never()).save(any());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void registerPayment_amountMismatch_throws422() {
        Long advisorId = 7L;
        Echeance echeance = buildTestEcheance(Echeance.Status.EN_ATTENTE, new BigDecimal("15000.00"));

        PaymentRegistrationRequest request = new PaymentRegistrationRequest();
        request.setInstallmentId(10L);
        request.setAmount(new BigDecimal("10000.00")); // Mismatch
        request.setPaymentMethod("ESPECES");

        when(echeanceRepository.findByIdAndAdvisorIdWithLock(10L, advisorId)).thenReturn(Optional.of(echeance));

        assertThatThrownBy(() -> paiementService.registerPayment(advisorId, request))
                .isInstanceOf(UnprocessableEntityException.class)
                .hasMessageContaining("Le montant payé (10000.00) ne correspond pas au montant total de l'échéance (15000.00)");

        verify(paiementRepository, never()).save(any());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void registerPayment_outOfPortfolioOrNotFound_throws404() {
        Long advisorId = 7L;

        PaymentRegistrationRequest request = new PaymentRegistrationRequest();
        request.setInstallmentId(999L);
        request.setAmount(new BigDecimal("15000.00"));
        request.setPaymentMethod("VIREMENT");

        when(echeanceRepository.findByIdAndAdvisorIdWithLock(999L, advisorId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paiementService.registerPayment(advisorId, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Installment not found: 999");

        verify(paiementRepository, never()).save(any());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void registerPayment_overdueInstallment_transitionsToPayee() {
        Long advisorId = 7L;
        Echeance echeance = buildTestEcheance(Echeance.Status.EN_RETARD, new BigDecimal("15000.00"));

        PaymentRegistrationRequest request = new PaymentRegistrationRequest();
        request.setInstallmentId(10L);
        request.setAmount(new BigDecimal("15000.00"));
        request.setPaymentMethod("CHEQUE");

        ChargeClientele advisor = echeance.getEcheancier().getCredit().getDemandeCredit().getClient().getChargeClientele();

        when(echeanceRepository.findByIdAndAdvisorIdWithLock(10L, advisorId)).thenReturn(Optional.of(echeance));
        when(chargeClienteleRepository.getReferenceById(advisorId)).thenReturn(advisor);
        when(paiementRepository.save(any(Paiement.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PaymentResponse mockResponse = PaymentResponse.builder()
                .id(2L)
                .installmentId(10L)
                .sequenceNumber(1)
                .creditId(100L)
                .amount(new BigDecimal("15000.00"))
                .paymentMethod("CHEQUE")
                .advisorId(7L)
                .build();
        when(paiementMapper.toResponse(any(Paiement.class))).thenReturn(mockResponse);

        PaymentResponse response = paiementService.registerPayment(advisorId, request);

        assertThat(response).isNotNull();
        assertThat(echeance.getStatus()).isEqualTo(Echeance.Status.PAYEE);
        verify(paiementRepository).save(any(Paiement.class));
        verify(notificationRepository).save(any(Notification.class));
    }

    @Test
    void getMyPayments_returnsPaginatedPayments() {
        Long clientId = 42L;
        PageRequest pageable = PageRequest.of(0, 20);

        Paiement paiement = new Paiement();
        paiement.setId(1001L);
        paiement.setAmount(new BigDecimal("15000.00"));
        paiement.setPaymentMethod("VIREMENT");

        Page<Paiement> paymentPage = new PageImpl<>(List.of(paiement), pageable, 1);
        when(paiementRepository.findByClientId(clientId, pageable)).thenReturn(paymentPage);

        PaymentResponse mockResponse = PaymentResponse.builder()
                .id(1001L)
                .amount(new BigDecimal("15000.00"))
                .paymentMethod("VIREMENT")
                .build();
        when(paiementMapper.toResponse(paiement)).thenReturn(mockResponse);

        Page<PaymentResponse> result = paiementService.getMyPayments(clientId, pageable);

        assertThat(result).isNotNull();
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(1001L);
        verify(paiementRepository).findByClientId(clientId, pageable);
    }
}

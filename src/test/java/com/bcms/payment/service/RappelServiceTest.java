package com.bcms.payment.service;

import com.bcms.advisor.ChargeClienteleRepository;
import com.bcms.entity.ChargeClientele;
import com.bcms.entity.Client;
import com.bcms.entity.Credit;
import com.bcms.entity.DemandeCredit;
import com.bcms.entity.Echeance;
import com.bcms.entity.Echeancier;
import com.bcms.entity.Rappel;
import com.bcms.exception.ResourceNotFoundException;
import com.bcms.exception.UnprocessableEntityException;
import com.bcms.payment.dto.CreateReminderRequest;
import com.bcms.payment.dto.OverdueInstallmentResponse;
import com.bcms.payment.dto.ReminderResponse;
import com.bcms.payment.mapper.RappelMapper;
import com.bcms.payment.repository.RappelRepository;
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
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RappelServiceTest {

    private static final ZoneId BANK_ZONE = ZoneId.of("Africa/Algiers");

    @Mock
    private EcheanceRepository echeanceRepository;

    @Mock
    private RappelRepository rappelRepository;

    @Mock
    private ChargeClienteleRepository chargeClienteleRepository;

    @Mock
    private RappelMapper rappelMapper;

    @InjectMocks
    private RappelService rappelService;

    @Test
    void getAdvisorOverdueInstallments_calculatesDaysOverdue_andBatchLoadsReminders() {
        Long advisorId = 7L;
        Pageable pageable = PageRequest.of(0, 20);

        ChargeClientele advisor = new ChargeClientele();
        advisor.setId(advisorId);
        advisor.setEmail("advisor@bcms.test");

        Client client = new Client();
        client.setId(42L);
        client.setFullName("Karim Benali");
        client.setEmail("karim.benali@bcms.test");
        client.setChargeClientele(advisor);

        DemandeCredit demande = new DemandeCredit();
        demande.setId(10L);
        demande.setClient(client);

        Credit credit = new Credit();
        credit.setId(100L);
        credit.setDemandeCredit(demande);

        Echeancier echeancier = new Echeancier();
        echeancier.setId(500L);
        echeancier.setCredit(credit);

        // Due date 10 days ago relative to Africa/Algiers today
        LocalDate todayAlgiers = LocalDate.now(BANK_ZONE);
        OffsetDateTime dueDate = todayAlgiers.minusDays(10)
                .atTime(LocalTime.NOON)
                .atZone(BANK_ZONE)
                .toOffsetDateTime();

        Echeance echeance = new Echeance();
        echeance.setId(1001L);
        echeance.setEcheancier(echeancier);
        echeance.setSequenceNumber(1);
        echeance.setDueDate(dueDate);
        echeance.setTotalPayment(new BigDecimal("25000.00"));
        echeance.setStatus(Echeance.Status.EN_RETARD);

        when(echeanceRepository.findOverdueByAdvisorFiltered(advisorId, null, null, pageable))
                .thenReturn(new PageImpl<>(List.of(echeance), pageable, 1));

        Rappel rappel = new Rappel();
        rappel.setId(9001L);
        rappel.setEcheance(echeance);
        rappel.setNote("Client contacted via phone");
        rappel.setChargeClientele(advisor);
        rappel.setCreatedAt(OffsetDateTime.now(ZoneOffset.UTC));

        when(rappelRepository.findByEcheanceIdInOrderByCreatedAtDesc(List.of(1001L)))
                .thenReturn(List.of(rappel));

        ReminderResponse reminderResp = ReminderResponse.builder()
                .id(9001L)
                .installmentId(1001L)
                .note("Client contacted via phone")
                .advisorId(advisorId)
                .advisorName("advisor@bcms.test")
                .createdAt(rappel.getCreatedAt())
                .build();

        when(rappelMapper.toResponse(rappel)).thenReturn(reminderResp);

        Page<OverdueInstallmentResponse> result = rappelService.getAdvisorOverdueInstallments(
                advisorId, null, null, pageable);

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);

        OverdueInstallmentResponse item = result.getContent().get(0);
        assertThat(item.getInstallmentId()).isEqualTo(1001L);
        assertThat(item.getCreditId()).isEqualTo(100L);
        assertThat(item.getClientId()).isEqualTo(42L);
        assertThat(item.getClientName()).isEqualTo("Karim Benali");
        assertThat(item.getClientEmail()).isEqualTo("karim.benali@bcms.test");
        assertThat(item.getSequenceNumber()).isEqualTo(1);
        assertThat(item.getDueDate()).isEqualTo(dueDate);
        assertThat(item.getTotalPayment()).isEqualByComparingTo(new BigDecimal("25000.00"));
        assertThat(item.getDaysOverdue()).isEqualTo(10L);
        assertThat(item.getReminders()).hasSize(1);
        assertThat(item.getReminders().get(0).getNote()).isEqualTo("Client contacted via phone");

        // Verify zero-N+1: batch query called once
        verify(rappelRepository, times(1)).findByEcheanceIdInOrderByCreatedAtDesc(List.of(1001L));
    }

    @Test
    void getAdvisorOverdueInstallments_whenEmptyPage_returnsEmptyPageWithoutBatchLoading() {
        Long advisorId = 7L;
        Pageable pageable = PageRequest.of(0, 20);

        when(echeanceRepository.findOverdueByAdvisorFiltered(advisorId, null, null, pageable))
                .thenReturn(Page.empty(pageable));

        Page<OverdueInstallmentResponse> result = rappelService.getAdvisorOverdueInstallments(
                advisorId, null, null, pageable);

        assertThat(result).isNotNull();
        assertThat(result.getContent()).isEmpty();
        verify(rappelRepository, never()).findByEcheanceIdInOrderByCreatedAtDesc(any());
    }

    @Test
    void createReminder_onOverdueInstallment_savesRappel() {
        Long advisorId = 7L;
        Long installmentId = 1001L;

        ChargeClientele advisor = new ChargeClientele();
        advisor.setId(advisorId);
        advisor.setEmail("advisor@bcms.test");

        Client client = new Client();
        client.setId(42L);
        client.setChargeClientele(advisor);

        DemandeCredit demande = new DemandeCredit();
        demande.setClient(client);

        Credit credit = new Credit();
        credit.setDemandeCredit(demande);

        Echeancier echeancier = new Echeancier();
        echeancier.setCredit(credit);

        Echeance echeance = new Echeance();
        echeance.setId(installmentId);
        echeance.setEcheancier(echeancier);
        echeance.setStatus(Echeance.Status.EN_RETARD);

        when(echeanceRepository.findById(installmentId)).thenReturn(Optional.of(echeance));
        when(chargeClienteleRepository.getReferenceById(advisorId)).thenReturn(advisor);

        CreateReminderRequest request = new CreateReminderRequest();
        request.setNote("Sent formal notice");

        Rappel savedRappel = new Rappel();
        savedRappel.setId(88L);
        savedRappel.setEcheance(echeance);
        savedRappel.setNote("Sent formal notice");
        savedRappel.setChargeClientele(advisor);

        when(rappelRepository.save(any(Rappel.class))).thenReturn(savedRappel);

        ReminderResponse reminderResp = ReminderResponse.builder()
                .id(88L)
                .installmentId(installmentId)
                .note("Sent formal notice")
                .advisorId(advisorId)
                .build();
        when(rappelMapper.toResponse(savedRappel)).thenReturn(reminderResp);

        ReminderResponse response = rappelService.createReminder(advisorId, installmentId, request);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(88L);
        assertThat(response.getNote()).isEqualTo("Sent formal notice");

        ArgumentCaptor<Rappel> captor = ArgumentCaptor.forClass(Rappel.class);
        verify(rappelRepository).save(captor.capture());
        Rappel captured = captor.getValue();
        assertThat(captured.getEcheance()).isEqualTo(echeance);
        assertThat(captured.getNote()).isEqualTo("Sent formal notice");
        assertThat(captured.getChargeClientele()).isEqualTo(advisor);
    }

    @Test
    void createReminder_outOfPortfolio_throws404() {
        Long advisorId = 7L;
        Long otherAdvisorId = 99L;
        Long installmentId = 1001L;

        ChargeClientele otherAdvisor = new ChargeClientele();
        otherAdvisor.setId(otherAdvisorId);

        Client client = new Client();
        client.setId(42L);
        client.setChargeClientele(otherAdvisor);

        DemandeCredit demande = new DemandeCredit();
        demande.setClient(client);

        Credit credit = new Credit();
        credit.setDemandeCredit(demande);

        Echeancier echeancier = new Echeancier();
        echeancier.setCredit(credit);

        Echeance echeance = new Echeance();
        echeance.setId(installmentId);
        echeance.setEcheancier(echeancier);
        echeance.setStatus(Echeance.Status.EN_RETARD);

        when(echeanceRepository.findById(installmentId)).thenReturn(Optional.of(echeance));

        CreateReminderRequest request = new CreateReminderRequest();
        request.setNote("Should fail");

        assertThatThrownBy(() -> rappelService.createReminder(advisorId, installmentId, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Installment not found: " + installmentId);

        verify(rappelRepository, never()).save(any());
    }

    @Test
    void createReminder_nonOverdueInstallment_throws422() {
        Long advisorId = 7L;
        Long installmentId = 1001L;

        ChargeClientele advisor = new ChargeClientele();
        advisor.setId(advisorId);

        Client client = new Client();
        client.setId(42L);
        client.setChargeClientele(advisor);

        DemandeCredit demande = new DemandeCredit();
        demande.setClient(client);

        Credit credit = new Credit();
        credit.setDemandeCredit(demande);

        Echeancier echeancier = new Echeancier();
        echeancier.setCredit(credit);

        Echeance echeance = new Echeance();
        echeance.setId(installmentId);
        echeance.setEcheancier(echeancier);
        echeance.setStatus(Echeance.Status.EN_ATTENTE);

        when(echeanceRepository.findById(installmentId)).thenReturn(Optional.of(echeance));

        CreateReminderRequest request = new CreateReminderRequest();
        request.setNote("Should fail non-overdue");

        assertThatThrownBy(() -> rappelService.createReminder(advisorId, installmentId, request))
                .isInstanceOf(UnprocessableEntityException.class)
                .hasMessageContaining("Cannot create reminder on non-overdue installment");

        verify(rappelRepository, never()).save(any());
    }
}

package com.bcms.credit;

import com.bcms.advisor.ChargeClienteleRepository;
import com.bcms.client.ClientRepository;
import com.bcms.credit.dto.AddCommentRequest;
import com.bcms.credit.dto.CommentaireResponse;
import com.bcms.credit.dto.DemandeCreditResponse;
import com.bcms.credit.dto.DemandeCreditSummaryResponse;
import com.bcms.credit.dto.SubmitDemandeCreditRequest;
import com.bcms.credit.mapper.DemandeCreditMapper;
import com.bcms.entity.ChargeClientele;
import com.bcms.entity.Client;
import com.bcms.entity.DemandeCredit;
import com.bcms.entity.LoanType;
import com.bcms.entity.Notification;
import com.bcms.exception.IllegalStatusTransitionException;
import com.bcms.exception.ResourceNotFoundException;
import com.bcms.loantype.LoanTypeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for DemandeCreditService — DEMANDE-02, DEMANDE-04, DEMANDE-06, DEMANDE-07, DEMANDE-08, DEMANDE-09.
 *
 * No Spring context — pure Mockito unit test following AdvisorServiceTest pattern.
 *
 * Coverage:
 *  1. submit: sets status EN_ATTENTE, returns DTO with EN_ATTENTE (DEMANDE-02)
 *  2. changeStatus: EN_ATTENTE → EN_ANALYSE succeeds, returns EN_ANALYSE response (DEMANDE-06)
 *  3. changeStatus: illegal transition (not EN_ATTENTE→EN_ANALYSE) throws IllegalStatusTransitionException (DEMANDE-07)
 *  4. changeStatus: non-owned request (advisor's client not owning) throws ResourceNotFoundException (T-04-05, 404-not-403)
 *  5. changeStatus: notification saved with correct recipient in same transaction (DEMANDE-09)
 *  6. getOwnRequest: non-owned request throws ResourceNotFoundException (DEMANDE-04, T-04-04)
 */
@ExtendWith(MockitoExtension.class)
class DemandeCreditServiceTest {

    @Mock
    private DemandeCreditRepository demandeCreditRepository;

    @Mock
    private CommentaireRepository commentaireRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private DemandeCreditMapper demandeCreditMapper;

    @Mock
    private LoanTypeRepository loanTypeRepository;

    @Mock
    private ClientRepository clientRepository;

    @Mock
    private ChargeClienteleRepository chargeClienteleRepository;

    @InjectMocks
    private DemandeCreditService demandeCreditService;

    // ─── Helper builders ─────────────────────────────────────────────────────

    private Client buildClient(Long clientId, ChargeClientele advisor) {
        Client client = new Client();
        client.setId(clientId);
        client.setFullName("Jean Dupont");
        client.setEmail("jean@test.com");
        client.setChargeClientele(advisor);
        return client;
    }

    private ChargeClientele buildAdvisor(Long advisorId) {
        ChargeClientele advisor = new ChargeClientele();
        advisor.setId(advisorId);
        return advisor;
    }

    private DemandeCredit buildDemande(Long id, Client client, DemandeCredit.Status status) {
        LoanType loanType = new LoanType();
        loanType.setId(1L);
        loanType.setCode("PRET_PERSONNEL");
        loanType.setLabel("Prêt personnel");

        DemandeCredit d = new DemandeCredit();
        d.setId(id);
        d.setClient(client);
        d.setLoanType(loanType);
        d.setAmount(new BigDecimal("5000.00"));
        d.setDurationMonths(12);
        d.setStatus(status);
        return d;
    }

    // ─── Test 1: submit sets status EN_ATTENTE (DEMANDE-02) ──────────────────

    @Test
    void submit_setsStatusEnAttente_returnsDtoWithEnAttente() {
        // Arrange
        Long clientId = 10L;
        SubmitDemandeCreditRequest req = new SubmitDemandeCreditRequest();
        req.setLoanTypeId(1L);
        req.setAmount(new BigDecimal("5000.00"));
        req.setDurationMonths(12);
        req.setPurpose("Achat voiture");

        Client client = new Client();
        client.setId(clientId);

        LoanType loanType = new LoanType();
        loanType.setId(1L);

        DemandeCredit saved = buildDemande(100L, client, DemandeCredit.Status.EN_ATTENTE);

        DemandeCreditResponse expectedResponse = DemandeCreditResponse.builder()
                .id(100L)
                .clientId(clientId)
                .status(DemandeCredit.Status.EN_ATTENTE)
                .build();

        when(clientRepository.findById(clientId)).thenReturn(Optional.of(client));
        when(loanTypeRepository.findById(1L)).thenReturn(Optional.of(loanType));
        when(demandeCreditRepository.save(any(DemandeCredit.class))).thenReturn(saved);
        when(demandeCreditMapper.toResponse(saved)).thenReturn(expectedResponse);

        // Act
        DemandeCreditResponse result = demandeCreditService.submit(clientId, req);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(DemandeCredit.Status.EN_ATTENTE);
        assertThat(result.getClientId()).isEqualTo(clientId);
    }

    // ─── Test 2: changeStatus EN_ATTENTE→EN_ANALYSE succeeds (DEMANDE-06) ───

    @Test
    void changeStatus_validTransition_returnsEnAnalyseResponse() {
        // Arrange
        Long advisorId = 1L;
        Long requestId = 100L;

        ChargeClientele advisor = buildAdvisor(advisorId);
        Client client = buildClient(10L, advisor);
        DemandeCredit demand = buildDemande(requestId, client, DemandeCredit.Status.EN_ATTENTE);

        DemandeCreditResponse expectedResponse = DemandeCreditResponse.builder()
                .id(requestId)
                .status(DemandeCredit.Status.EN_ANALYSE)
                .build();

        when(demandeCreditRepository.findById(requestId)).thenReturn(Optional.of(demand));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
        when(demandeCreditMapper.toResponse(demand)).thenReturn(expectedResponse);

        // Act
        DemandeCreditResponse result = demandeCreditService.changeStatus(
                advisorId, requestId, DemandeCredit.Status.EN_ANALYSE);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(DemandeCredit.Status.EN_ANALYSE);
    }

    // ─── Test 3: changeStatus illegal transition throws 422 (DEMANDE-07) ────

    @Test
    void changeStatus_illegalTransition_toValidee_throwsIllegalStatusTransitionException() {
        // Arrange — trying to go directly to VALIDEE (only EN_ATTENTE→EN_ANALYSE is valid)
        Long advisorId = 1L;
        Long requestId = 100L;

        ChargeClientele advisor = buildAdvisor(advisorId);
        Client client = buildClient(10L, advisor);
        DemandeCredit demand = buildDemande(requestId, client, DemandeCredit.Status.EN_ATTENTE);

        when(demandeCreditRepository.findById(requestId)).thenReturn(Optional.of(demand));

        // Act + Assert
        assertThatThrownBy(() -> demandeCreditService.changeStatus(
                advisorId, requestId, DemandeCredit.Status.VALIDEE))
                .isInstanceOf(IllegalStatusTransitionException.class);
    }

    @Test
    void changeStatus_illegalTransition_fromEnAnalyse_throwsIllegalStatusTransitionException() {
        // Arrange — request already EN_ANALYSE; no further transition is valid in Phase 4
        Long advisorId = 1L;
        Long requestId = 100L;

        ChargeClientele advisor = buildAdvisor(advisorId);
        Client client = buildClient(10L, advisor);
        DemandeCredit demand = buildDemande(requestId, client, DemandeCredit.Status.EN_ANALYSE);

        when(demandeCreditRepository.findById(requestId)).thenReturn(Optional.of(demand));

        // Act + Assert — current is EN_ANALYSE, any transition is illegal
        assertThatThrownBy(() -> demandeCreditService.changeStatus(
                advisorId, requestId, DemandeCredit.Status.EN_ANALYSE))
                .isInstanceOf(IllegalStatusTransitionException.class);
    }

    // ─── Test 4: changeStatus for non-owned request throws 404 (T-04-05) ────

    @Test
    void changeStatus_notOwnedByAdvisor_throwsResourceNotFoundException() {
        // Arrange — advisor 1 tries to modify a request whose client belongs to advisor 2
        Long advisorId = 1L;
        Long otherAdvisorId = 2L;
        Long requestId = 100L;

        ChargeClientele otherAdvisor = buildAdvisor(otherAdvisorId);
        Client client = buildClient(10L, otherAdvisor); // assigned to advisor 2
        DemandeCredit demand = buildDemande(requestId, client, DemandeCredit.Status.EN_ATTENTE);

        when(demandeCreditRepository.findById(requestId)).thenReturn(Optional.of(demand));

        // Act + Assert — 404 not 403: hides existence from unauthorized advisor (T-04-05)
        assertThatThrownBy(() -> demandeCreditService.changeStatus(
                advisorId, requestId, DemandeCredit.Status.EN_ANALYSE))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ─── Test 5: changeStatus creates notification for client (DEMANDE-09) ──

    @Test
    void changeStatus_validTransition_createsNotificationForClient() {
        // Arrange
        Long advisorId = 1L;
        Long requestId = 100L;

        ChargeClientele advisor = buildAdvisor(advisorId);
        Client client = buildClient(10L, advisor);
        DemandeCredit demand = buildDemande(requestId, client, DemandeCredit.Status.EN_ATTENTE);

        DemandeCreditResponse expectedResponse = DemandeCreditResponse.builder()
                .id(requestId)
                .status(DemandeCredit.Status.EN_ANALYSE)
                .build();

        when(demandeCreditRepository.findById(requestId)).thenReturn(Optional.of(demand));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
        when(demandeCreditMapper.toResponse(demand)).thenReturn(expectedResponse);

        // Act
        demandeCreditService.changeStatus(advisorId, requestId, DemandeCredit.Status.EN_ANALYSE);

        // Assert — capture the notification to verify recipient = request's client (DEMANDE-09, NOTIF-02)
        ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(notifCaptor.capture());

        Notification saved = notifCaptor.getValue();
        assertThat(saved.getRecipient()).isSameAs(client);
        assertThat(saved.getType()).isEqualTo("STATUS_CHANGE");
        assertThat(saved.isRead()).isFalse();
        assertThat(saved.getMessage()).isNotBlank();
    }

    // ─── Test 6: getOwnRequest non-owned returns 404 (DEMANDE-04, T-04-04) ──

    @Test
    void getOwnRequest_notOwnedByClient_throwsResourceNotFoundException() {
        // Arrange — client 10 trying to access request owned by client 20
        Long clientId = 10L;
        Long requestId = 100L;

        when(demandeCreditRepository.findByIdAndClientId(requestId, clientId))
                .thenReturn(Optional.empty());

        // Act + Assert — 404 hides existence from unauthorized client (T-04-04)
        assertThatThrownBy(() -> demandeCreditService.getOwnRequest(clientId, requestId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("100");
    }
}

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
import com.bcms.entity.Credit;
import com.bcms.entity.DemandeCredit;
import com.bcms.entity.LoanType;
import com.bcms.entity.Notification;
import com.bcms.exception.IllegalStatusTransitionException;
import com.bcms.exception.ResourceNotFoundException;
import com.bcms.exception.UnprocessableEntityException;
import com.bcms.loantype.LoanTypeRepository;
import com.bcms.repayment.CreditRepository;
import com.bcms.repayment.RepaymentScheduleService;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for DemandeCreditService — DEMANDE-02, DEMANDE-04, DEMANDE-06, DEMANDE-07, DEMANDE-08, DEMANDE-09
 * plus Phase 5 APPROBATION-01 through APPROBATION-05.
 *
 * No Spring context — pure Mockito unit test following AdvisorServiceTest pattern.
 *
 * Coverage:
 *  Phase 4:
 *  1. submit: sets status EN_ATTENTE, returns DTO with EN_ATTENTE (DEMANDE-02)
 *  2. changeStatus: EN_ATTENTE → EN_ANALYSE succeeds, returns EN_ANALYSE response (DEMANDE-06)
 *  3. changeStatus: illegal transition throws IllegalStatusTransitionException (DEMANDE-07)
 *  4. changeStatus: non-owned request throws ResourceNotFoundException (T-04-05, 404-not-403)
 *  5. changeStatus: notification saved with correct recipient in same transaction (DEMANDE-09)
 *  6. getOwnRequest: non-owned request throws ResourceNotFoundException (DEMANDE-04, T-04-04)
 *
 *  Phase 5:
 *  7.  changeStatus: EN_ANALYSE → VALIDEE creates Credit and schedule (APPROBATION-01, APPROBATION-02)
 *  8.  changeStatus: VALIDEE Credit fields correct (APPROBATION-05)
 *  9.  changeStatus: VALIDEE creates approval notification (APPROBATION-04, D-12)
 * 10.  changeStatus: EN_ANALYSE → REFUSEE sets rejection reason (APPROBATION-03)
 * 11.  changeStatus: REFUSEE with blank/null reason throws 422 (APPROBATION-03)
 * 12.  changeStatus: REFUSEE creates rejection notification (APPROBATION-04, D-04)
 * 13.  changeStatus: out-of-portfolio demand throws 404 (T-05-04)
 * 14.  changeStatus: illegal transition from VALIDEE throws 422 (T-05-06)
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

    // ─── Phase 5 mocks (new constructor dependencies added in Task 2) ─────────

    @Mock
    private CreditRepository creditRepository;

    @Mock
    private RepaymentScheduleService repaymentScheduleService;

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
        loanType.setDefaultRate(new BigDecimal("5.50")); // needed for Phase 5 annualRate assertions (D-01)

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

        // Act — updated to 4-arg signature (null rejectionReason for Phase 4 EN_ATTENTE → EN_ANALYSE path)
        DemandeCreditResponse result = demandeCreditService.changeStatus(
                advisorId, requestId, DemandeCredit.Status.EN_ANALYSE, null);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(DemandeCredit.Status.EN_ANALYSE);
    }

    // ─── Test 3: changeStatus illegal transition throws 422 (DEMANDE-07) ────

    @Test
    void changeStatus_illegalTransition_toValidee_throwsIllegalStatusTransitionException() {
        // Arrange — trying to go directly EN_ATTENTE → VALIDEE (only EN_ATTENTE→EN_ANALYSE is valid)
        Long advisorId = 1L;
        Long requestId = 100L;

        ChargeClientele advisor = buildAdvisor(advisorId);
        Client client = buildClient(10L, advisor);
        DemandeCredit demand = buildDemande(requestId, client, DemandeCredit.Status.EN_ATTENTE);

        when(demandeCreditRepository.findById(requestId)).thenReturn(Optional.of(demand));

        // Act + Assert
        assertThatThrownBy(() -> demandeCreditService.changeStatus(
                advisorId, requestId, DemandeCredit.Status.VALIDEE, null))
                .isInstanceOf(IllegalStatusTransitionException.class);
    }

    @Test
    void changeStatus_illegalTransition_fromEnAnalyse_throwsIllegalStatusTransitionException() {
        // Arrange — request already EN_ANALYSE; EN_ANALYSE → EN_ANALYSE is not a valid transition
        Long advisorId = 1L;
        Long requestId = 100L;

        ChargeClientele advisor = buildAdvisor(advisorId);
        Client client = buildClient(10L, advisor);
        DemandeCredit demand = buildDemande(requestId, client, DemandeCredit.Status.EN_ANALYSE);

        when(demandeCreditRepository.findById(requestId)).thenReturn(Optional.of(demand));

        // Act + Assert — EN_ANALYSE → EN_ANALYSE is not a valid transition
        assertThatThrownBy(() -> demandeCreditService.changeStatus(
                advisorId, requestId, DemandeCredit.Status.EN_ANALYSE, null))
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
                advisorId, requestId, DemandeCredit.Status.EN_ANALYSE, null))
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

        // Act — updated to 4-arg signature
        demandeCreditService.changeStatus(advisorId, requestId, DemandeCredit.Status.EN_ANALYSE, null);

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

    // ─── Phase 5 Tests: APPROBATION-01 through APPROBATION-05 ────────────────

    // ─── Test 7: EN_ANALYSE → VALIDEE creates Credit and schedule ────────────

    @Test
    void changeStatus_enAnalyseToValidee_createsCreditAndSchedule() {
        // Arrange
        Long advisorId = 1L;
        Long requestId = 100L;
        BigDecimal totalCostStub = new BigDecimal("6125.50");

        ChargeClientele advisor = buildAdvisor(advisorId);
        Client client = buildClient(10L, advisor);
        DemandeCredit demand = buildDemande(requestId, client, DemandeCredit.Status.EN_ANALYSE);

        DemandeCreditResponse expectedResponse = DemandeCreditResponse.builder()
                .id(requestId)
                .status(DemandeCredit.Status.VALIDEE)
                .build();

        when(demandeCreditRepository.findById(requestId)).thenReturn(Optional.of(demand));
        when(creditRepository.save(any(Credit.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repaymentScheduleService.generate(any(Credit.class))).thenReturn(totalCostStub);
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
        when(demandeCreditMapper.toResponse(demand)).thenReturn(expectedResponse);

        // Act
        DemandeCreditResponse result = demandeCreditService.changeStatus(
                advisorId, requestId, DemandeCredit.Status.VALIDEE, null);

        // Assert: Credit saved twice, schedule generated, notification created (APPROBATION-01, APPROBATION-02)
        verify(creditRepository, times(2)).save(any(Credit.class));
        verify(repaymentScheduleService).generate(any(Credit.class));
        verify(notificationRepository).save(any(Notification.class));
        assertThat(demand.getStatus()).isEqualTo(DemandeCredit.Status.VALIDEE);
        assertThat(result).isNotNull();
    }

    // ─── Test 8: VALIDEE Credit fields correct (APPROBATION-05) ─────────────

    @Test
    void changeStatus_validee_creditFieldsCorrect() {
        // Arrange
        Long advisorId = 1L;
        Long requestId = 100L;
        BigDecimal totalCostStub = new BigDecimal("6125.50");

        ChargeClientele advisor = buildAdvisor(advisorId);
        Client client = buildClient(10L, advisor);
        DemandeCredit demand = buildDemande(requestId, client, DemandeCredit.Status.EN_ANALYSE);

        when(demandeCreditRepository.findById(requestId)).thenReturn(Optional.of(demand));
        when(creditRepository.save(any(Credit.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repaymentScheduleService.generate(any(Credit.class))).thenReturn(totalCostStub);
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
        when(demandeCreditMapper.toResponse(demand)).thenReturn(DemandeCreditResponse.builder()
                .id(requestId).status(DemandeCredit.Status.VALIDEE).build());

        // Act
        demandeCreditService.changeStatus(advisorId, requestId, DemandeCredit.Status.VALIDEE, null);

        // Assert: capture Credit passed to creditRepository.save (APPROBATION-05)
        ArgumentCaptor<Credit> creditCaptor = ArgumentCaptor.forClass(Credit.class);
        verify(creditRepository, times(2)).save(creditCaptor.capture());
        Credit savedCredit = creditCaptor.getValue(); // last captured (same object, totalCost already set)

        LoanType loanType = demand.getLoanType();
        assertThat(savedCredit.getLoanType()).isEqualTo(loanType.getLabel());                          // D-02: label snapshot
        assertThat(savedCredit.getAnnualRate().compareTo(loanType.getDefaultRate())).isZero();         // D-01: from defaultRate
        assertThat(savedCredit.getPrincipalAmount().compareTo(demand.getAmount())).isZero();
        assertThat(savedCredit.getTotalInstallments()).isEqualTo(demand.getDurationMonths());
        assertThat(savedCredit.getTotalCost().compareTo(totalCostStub)).isZero();                      // set from generate() return
    }

    // ─── Test 9: VALIDEE creates approval notification (APPROBATION-04, D-12) ─

    @Test
    void changeStatus_validee_createsApprovalNotification() {
        // Arrange
        Long advisorId = 1L;
        Long requestId = 100L;

        ChargeClientele advisor = buildAdvisor(advisorId);
        Client client = buildClient(10L, advisor);
        DemandeCredit demand = buildDemande(requestId, client, DemandeCredit.Status.EN_ANALYSE);

        when(demandeCreditRepository.findById(requestId)).thenReturn(Optional.of(demand));
        when(creditRepository.save(any(Credit.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repaymentScheduleService.generate(any(Credit.class))).thenReturn(new BigDecimal("6125.50"));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
        when(demandeCreditMapper.toResponse(demand)).thenReturn(DemandeCreditResponse.builder()
                .id(requestId).status(DemandeCredit.Status.VALIDEE).build());

        // Act
        demandeCreditService.changeStatus(advisorId, requestId, DemandeCredit.Status.VALIDEE, null);

        // Assert: notification message contains "approuvée" (D-12)
        ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(notifCaptor.capture());
        assertThat(notifCaptor.getValue().getMessage()).contains("approuvée");
    }

    // ─── Test 10: EN_ANALYSE → REFUSEE sets rejection reason (APPROBATION-03) ─

    @Test
    void changeStatus_enAnalyseToRefusee_setsRejectionReason() {
        // Arrange
        Long advisorId = 1L;
        Long requestId = 100L;
        String reason = "Revenus insuffisants";

        ChargeClientele advisor = buildAdvisor(advisorId);
        Client client = buildClient(10L, advisor);
        DemandeCredit demand = buildDemande(requestId, client, DemandeCredit.Status.EN_ANALYSE);

        DemandeCreditResponse expectedResponse = DemandeCreditResponse.builder()
                .id(requestId)
                .status(DemandeCredit.Status.REFUSEE)
                .build();

        when(demandeCreditRepository.findById(requestId)).thenReturn(Optional.of(demand));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
        when(demandeCreditMapper.toResponse(demand)).thenReturn(expectedResponse);

        // Act
        DemandeCreditResponse result = demandeCreditService.changeStatus(
                advisorId, requestId, DemandeCredit.Status.REFUSEE, reason);

        // Assert
        assertThat(demand.getStatus()).isEqualTo(DemandeCredit.Status.REFUSEE);
        assertThat(demand.getRejectionReason()).isEqualTo(reason);
        assertThat(result.getStatus()).isEqualTo(DemandeCredit.Status.REFUSEE);
    }

    // ─── Test 11: REFUSEE with blank/null reason throws 422 (APPROBATION-03) ─

    @Test
    void changeStatus_refusee_blankReason_throws422() {
        // Arrange
        Long advisorId = 1L;
        Long requestId = 100L;

        ChargeClientele advisor = buildAdvisor(advisorId);
        Client client = buildClient(10L, advisor);
        DemandeCredit demand = buildDemande(requestId, client, DemandeCredit.Status.EN_ANALYSE);

        when(demandeCreditRepository.findById(requestId)).thenReturn(Optional.of(demand));

        // Act + Assert: null reason → UnprocessableEntityException (422)
        assertThatThrownBy(() -> demandeCreditService.changeStatus(
                advisorId, requestId, DemandeCredit.Status.REFUSEE, null))
                .isInstanceOf(UnprocessableEntityException.class);

        // Assert: blank reason → UnprocessableEntityException (422)
        assertThatThrownBy(() -> demandeCreditService.changeStatus(
                advisorId, requestId, DemandeCredit.Status.REFUSEE, "   "))
                .isInstanceOf(UnprocessableEntityException.class);

        // Assert: no Credit ever created on rejection (creditRepository.save never invoked)
        verify(creditRepository, never()).save(any(Credit.class));
    }

    // ─── Test 12: REFUSEE creates rejection notification (APPROBATION-04, D-04) ─

    @Test
    void changeStatus_refusee_createsRejectionNotification() {
        // Arrange
        Long advisorId = 1L;
        Long requestId = 100L;
        String reason = "Dossier incomplet";

        ChargeClientele advisor = buildAdvisor(advisorId);
        Client client = buildClient(10L, advisor);
        DemandeCredit demand = buildDemande(requestId, client, DemandeCredit.Status.EN_ANALYSE);

        when(demandeCreditRepository.findById(requestId)).thenReturn(Optional.of(demand));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
        when(demandeCreditMapper.toResponse(demand)).thenReturn(DemandeCreditResponse.builder()
                .id(requestId).status(DemandeCredit.Status.REFUSEE).build());

        // Act
        demandeCreditService.changeStatus(advisorId, requestId, DemandeCredit.Status.REFUSEE, reason);

        // Assert: notification contains "refusée" and the reason text (D-04)
        ArgumentCaptor<Notification> notifCaptor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(notifCaptor.capture());
        Notification notification = notifCaptor.getValue();
        assertThat(notification.getMessage()).contains("refusée");
        assertThat(notification.getMessage()).contains(reason);
    }

    // ─── Test 13: out-of-portfolio demand throws 404-not-403 (T-05-04) ───────

    @Test
    void changeStatus_outOfPortfolio_throws404() {
        // Arrange — advisor 1 tries to approve a request whose client is assigned to advisor 2
        Long advisorId = 1L;
        Long otherAdvisorId = 2L;
        Long requestId = 100L;

        ChargeClientele otherAdvisor = buildAdvisor(otherAdvisorId);
        Client client = buildClient(10L, otherAdvisor);
        DemandeCredit demand = buildDemande(requestId, client, DemandeCredit.Status.EN_ANALYSE);

        when(demandeCreditRepository.findById(requestId)).thenReturn(Optional.of(demand));

        // Act + Assert — 404-not-403 hides request existence from unauthorized advisor (T-05-04)
        assertThatThrownBy(() -> demandeCreditService.changeStatus(
                advisorId, requestId, DemandeCredit.Status.VALIDEE, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ─── Test 14: illegal transition throws 422 (T-05-06) ───────────────────

    @Test
    void changeStatus_illegalTransition_throws422() {
        // Arrange — advisor tries to re-approve an already-VALIDEE request (double approval, T-05-06)
        Long advisorId = 1L;
        Long requestId = 100L;

        ChargeClientele advisor = buildAdvisor(advisorId);
        Client client = buildClient(10L, advisor);
        DemandeCredit demand = buildDemande(requestId, client, DemandeCredit.Status.VALIDEE);

        when(demandeCreditRepository.findById(requestId)).thenReturn(Optional.of(demand));

        // Act + Assert — VALIDEE → VALIDEE is not a valid transition (T-05-06)
        assertThatThrownBy(() -> demandeCreditService.changeStatus(
                advisorId, requestId, DemandeCredit.Status.VALIDEE, null))
                .isInstanceOf(IllegalStatusTransitionException.class);
    }
}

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
import com.bcms.entity.Commentaire;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service for the full loan request lifecycle (DEMANDE-01 through DEMANDE-09, APPROBATION-01 through APPROBATION-05).
 *
 * Security model:
 *  - Client methods scope results to the authenticated client's own requests.
 *    Non-owned requests return 404 (not 403) to hide existence (T-04-04, D-05).
 *  - Advisor methods scope results to requests from the advisor's assigned clients
 *    via the join path: DemandeCredit → client → chargeClientele.id = advisorId.
 *    Non-scoped requests return 404 (T-04-05, T-05-04).
 *
 * Transaction strategy (OSIV OFF — spring.jpa.open-in-view=false):
 *  - All write methods: @Transactional (default propagation REQUIRED)
 *  - All read methods:  @Transactional(readOnly = true)
 *  - All entity→DTO mapping via demandeCreditMapper happens INSIDE the transaction
 *    so that LAZY associations (client, loanType) can be accessed without
 *    LazyInitializationException (RESEARCH Pitfall 2, Pattern 2).
 *
 * Notification atomicity (NOTIF-02, DEMANDE-09, APPROBATION-04):
 *  - notificationRepository.save() is called inside changeStatus() —
 *    the same @Transactional method as the status update and Credit creation.
 *  - Same propagation = REQUIRED guarantees: if the status change rolls back,
 *    the notification also rolls back (no phantom notifications).
 *
 * Phase 5 state machine (APPROBATION-01 through APPROBATION-05):
 *  - EN_ATTENTE → EN_ANALYSE: Phase 4 path (advisor reviews the request)
 *  - EN_ANALYSE → VALIDEE: approval path — creates Credit + Echeancier atomically
 *  - EN_ANALYSE → REFUSEE: rejection path — stores rejectionReason (mandatory)
 *  - any other combination: throws IllegalStatusTransitionException (422)
 *
 * Constructor injection only — no @Autowired field injection (CLAUDE.md).
 * All imports are jakarta.* / Spring namespaces (never javax.*).
 */
@Service
public class DemandeCreditService {

    private final DemandeCreditRepository demandeCreditRepository;
    private final CommentaireRepository commentaireRepository;
    private final NotificationRepository notificationRepository;
    private final ChargeClienteleRepository chargeClienteleRepository;
    private final LoanTypeRepository loanTypeRepository;
    private final DemandeCreditMapper demandeCreditMapper;
    private final ClientRepository clientRepository;
    private final CreditRepository creditRepository;
    private final RepaymentScheduleService repaymentScheduleService;

    public DemandeCreditService(
            DemandeCreditRepository demandeCreditRepository,
            CommentaireRepository commentaireRepository,
            NotificationRepository notificationRepository,
            ChargeClienteleRepository chargeClienteleRepository,
            LoanTypeRepository loanTypeRepository,
            DemandeCreditMapper demandeCreditMapper,
            ClientRepository clientRepository,
            CreditRepository creditRepository,
            RepaymentScheduleService repaymentScheduleService) {
        this.demandeCreditRepository = demandeCreditRepository;
        this.commentaireRepository = commentaireRepository;
        this.notificationRepository = notificationRepository;
        this.chargeClienteleRepository = chargeClienteleRepository;
        this.loanTypeRepository = loanTypeRepository;
        this.demandeCreditMapper = demandeCreditMapper;
        this.clientRepository = clientRepository;
        this.creditRepository = creditRepository;
        this.repaymentScheduleService = repaymentScheduleService;
    }

    // ─── CLIENT OPERATIONS ────────────────────────────────────────────────────

    /**
     * Submit a new loan request for the authenticated client (DEMANDE-01, DEMANDE-02).
     *
     * Loads the Client and LoanType entities by ID; builds a new DemandeCredit
     * with status EN_ATTENTE; persists and returns the full response DTO.
     *
     * Status EN_ATTENTE is set unconditionally — clients cannot submit in any other status.
     *
     * @param clientId the authenticated client's ID (from @AuthenticationPrincipal)
     * @param req      validated request body (loanTypeId, amount, durationMonths, purpose)
     * @return full DemandeCreditResponse with status EN_ATTENTE
     * @throws ResourceNotFoundException if clientId or loanTypeId does not exist
     */
    @Transactional
    public DemandeCreditResponse submit(Long clientId, SubmitDemandeCreditRequest req) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Client not found: " + clientId));

        LoanType loanType = loanTypeRepository.findById(req.getLoanTypeId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Loan type not found: " + req.getLoanTypeId()));

        DemandeCredit demand = new DemandeCredit();
        demand.setClient(client);
        demand.setLoanType(loanType);
        demand.setAmount(req.getAmount());
        demand.setDurationMonths(req.getDurationMonths());
        demand.setPurpose(req.getPurpose());
        demand.setStatus(DemandeCredit.Status.EN_ATTENTE);

        DemandeCredit saved = demandeCreditRepository.save(demand);
        return demandeCreditMapper.toResponse(saved);
    }

    /**
     * Return a list of all loan requests submitted by the given client (DEMANDE-03, D-05).
     *
     * Results are scoped to clientId — no cross-client data leakage.
     * Mapping inside the transaction ensures LAZY association access is safe (Pitfall 2).
     *
     * @param clientId the authenticated client's ID
     * @return list of DemandeCreditSummaryResponse for all the client's requests
     */
    @Transactional(readOnly = true)
    public List<DemandeCreditSummaryResponse> listOwnRequests(Long clientId) {
        return demandeCreditRepository.findByClientId(clientId)
                .stream()
                .map(demandeCreditMapper::toSummary)
                .collect(Collectors.toList());
    }

    /**
     * Return the full detail of a specific loan request owned by the given client (DEMANDE-04, D-05).
     *
     * Ownership is enforced at the repository level via findByIdAndClientId:
     * a request belonging to another client returns empty → 404 (not 403, T-04-04).
     *
     * @param clientId  the authenticated client's ID
     * @param id        the request ID (untrusted path parameter)
     * @return full DemandeCreditResponse for the owned request
     * @throws ResourceNotFoundException if the request does not exist OR belongs to another client
     */
    @Transactional(readOnly = true)
    public DemandeCreditResponse getOwnRequest(Long clientId, Long id) {
        DemandeCredit demand = demandeCreditRepository.findByIdAndClientId(id, clientId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Loan request not found: " + id));
        return demandeCreditMapper.toResponse(demand);
    }

    // ─── ADVISOR OPERATIONS ───────────────────────────────────────────────────

    /**
     * Return a paginated, filterable list of loan requests from the advisor's assigned clients
     * (DEMANDE-05, D-06, D-07, T-04-05).
     *
     * All filter parameters are optional (null = no filter on that dimension).
     * fromDate/toDate are OffsetDateTime (converted from LocalDate in the controller).
     * page.map() runs inside the @Transactional session — LAZY access is safe.
     *
     * @param advisorId the authenticated advisor's ID
     * @param status    optional status filter (exact match)
     * @param clientId  optional client filter (exact numeric match per D-07)
     * @param fromDate  optional lower bound on createdAt (midnight UTC)
     * @param toDate    optional upper bound on createdAt (exclusive: next-day midnight UTC from controller)
     * @param pageable  pagination parameters
     * @return paginated DemandeCreditSummaryResponse
     */
    @Transactional(readOnly = true)
    public Page<DemandeCreditSummaryResponse> listByAdvisor(
            Long advisorId,
            DemandeCredit.Status status,
            Long clientId,
            OffsetDateTime fromDate,
            OffsetDateTime toDate,
            Pageable pageable) {
        return demandeCreditRepository
                .findByAdvisorFiltered(advisorId, status, clientId, fromDate, toDate, pageable)
                .map(demandeCreditMapper::toSummary);
    }

    /**
     * Change the status of a loan request (DEMANDE-06, DEMANDE-07, DEMANDE-09, APPROBATION-01 through APPROBATION-05).
     *
     * State machine (Phase 4 + Phase 5):
     *  - EN_ATTENTE → EN_ANALYSE: advisor moves request into review (Phase 4 path). rejectionReason ignored.
     *  - EN_ANALYSE → VALIDEE:   approval — creates Credit and Echeancier atomically in this transaction.
     *                             annualRate sourced from LoanType.defaultRate (D-01).
     *                             loanType snapshot from LoanType.label (D-02).
     *                             totalCost set from repaymentScheduleService.generate() return value.
     *  - EN_ANALYSE → REFUSEE:   rejection — rejectionReason MUST be non-null and non-blank (422 otherwise).
     *                             Stores reason on demand; does NOT create a Credit.
     *  - any other combination:  throws IllegalStatusTransitionException → 422.
     *
     * Scope check: the request's client must be assigned to the advisor identified by advisorId.
     * If not, returns 404 (not 403) to hide request existence (T-04-05, T-05-04).
     *
     * Notification: createStatusChangeNotification() is called in the same @Transactional
     * method — atomicity with the status update is guaranteed (NOTIF-02, APPROBATION-04).
     *
     * @param advisorId       the authenticated advisor's ID
     * @param requestId       the request to update (untrusted path parameter)
     * @param newStatus       the target status
     * @param rejectionReason required for REFUSEE; ignored (null) for other transitions
     * @return updated DemandeCreditResponse with the new status
     * @throws ResourceNotFoundException         if not found or not in advisor's portfolio (404-not-403)
     * @throws IllegalStatusTransitionException  if the (current, newStatus) pair is not a valid transition (422)
     * @throws UnprocessableEntityException      if newStatus is REFUSEE and rejectionReason is null or blank (422)
     */
    @Transactional
    public DemandeCreditResponse changeStatus(
            Long advisorId, Long requestId, DemandeCredit.Status newStatus, String rejectionReason) {

        DemandeCredit demand = demandeCreditRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Loan request not found: " + requestId));

        // Scope check: advisor can only modify requests of their assigned clients (T-04-05, T-05-04)
        if (!demand.getClient().getChargeClientele().getId().equals(advisorId)) {
            throw new ResourceNotFoundException("Loan request not found: " + requestId);
        }

        DemandeCredit.Status current = demand.getStatus();

        if (current == DemandeCredit.Status.EN_ATTENTE
                && newStatus == DemandeCredit.Status.EN_ANALYSE) {
            // Phase 4 path: advisor moves request into review — no Credit created
            demand.setStatus(newStatus);

        } else if (current == DemandeCredit.Status.EN_ANALYSE
                && newStatus == DemandeCredit.Status.VALIDEE) {
            // Phase 5 approval path (APPROBATION-01, APPROBATION-02, APPROBATION-05)
            // LoanType is LAZY — safe inside this @Transactional method (OSIV OFF)
            LoanType loanType = demand.getLoanType();
            OffsetDateTime startDate = OffsetDateTime.now(ZoneOffset.UTC);

            Credit credit = new Credit();
            credit.setDemandeCredit(demand);
            credit.setLoanType(loanType.getLabel());            // D-02: VARCHAR snapshot of label at approval time
            credit.setPrincipalAmount(demand.getAmount());
            credit.setAnnualRate(loanType.getDefaultRate());    // D-01: sourced from LoanType.defaultRate
            credit.setStartDate(startDate);
            credit.setTotalInstallments(demand.getDurationMonths());
            credit.setTotalCost(BigDecimal.ZERO);               // placeholder; updated after generate()
            creditRepository.save(credit);                      // first save: get PK for Echeancier FK

            BigDecimal totalCost = repaymentScheduleService.generate(credit); // runs in same TX (REQUIRED)
            credit.setTotalCost(totalCost);
            creditRepository.save(credit);                      // second save: persist final totalCost

            demand.setStatus(newStatus);

        } else if (current == DemandeCredit.Status.EN_ANALYSE
                && newStatus == DemandeCredit.Status.REFUSEE) {
            // Phase 5 rejection path (APPROBATION-03)
            // Guard: rejectionReason is mandatory BEFORE any persistence (T-05-05)
            if (rejectionReason == null || rejectionReason.isBlank()) {
                throw new UnprocessableEntityException("Rejection reason is mandatory");
            }
            demand.setRejectionReason(rejectionReason);
            demand.setStatus(newStatus);

        } else {
            // Any other (current, newStatus) pair is illegal (T-05-06)
            throw new IllegalStatusTransitionException(
                    String.format("Illegal transition: %s → %s", current, newStatus));
        }

        // Notification in same transaction as status change (NOTIF-02, APPROBATION-04, DEMANDE-09)
        createStatusChangeNotification(demand, rejectionReason);

        return demandeCreditMapper.toResponse(demand);
    }

    /**
     * Add a text comment to a loan request (DEMANDE-08, D-10).
     *
     * Scope check same as changeStatus: advisor must own the request's client (T-04-05).
     * Builds and persists a Commentaire entity, then returns a CommentaireResponse built
     * directly from the saved entity (no mapper — Commentaire has no LAZY path issue here
     * since we access chargeClientele.getId() on the getReferenceById proxy inside the txn).
     *
     * @param advisorId the authenticated advisor's ID
     * @param requestId the target loan request (untrusted path parameter)
     * @param req       validated request body containing the comment text
     * @return CommentaireResponse with the saved comment's id, text, advisorId, createdAt
     * @throws ResourceNotFoundException if not found or not in advisor's portfolio (404-not-403)
     */
    @Transactional
    public CommentaireResponse addComment(Long advisorId, Long requestId, AddCommentRequest req) {
        DemandeCredit demand = demandeCreditRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Loan request not found: " + requestId));

        // Scope check (T-04-05, 404-not-403)
        if (!demand.getClient().getChargeClientele().getId().equals(advisorId)) {
            throw new ResourceNotFoundException("Loan request not found: " + requestId);
        }

        // Load the ChargeClientele proxy — getReferenceById is safe inside the transaction
        ChargeClientele advisor = chargeClienteleRepository.getReferenceById(advisorId);

        Commentaire commentaire = new Commentaire();
        commentaire.setDemandeCredit(demand);
        commentaire.setChargeClientele(advisor);
        commentaire.setText(req.getText());

        Commentaire saved = commentaireRepository.save(commentaire);

        return CommentaireResponse.builder()
                .id(saved.getId())
                .text(saved.getText())
                .advisorId(advisorId)
                .createdAt(saved.getCreatedAt())
                .build();
    }

    // ─── PRIVATE HELPERS ──────────────────────────────────────────────────────

    /**
     * Create and persist a Notification for the request's client.
     *
     * Called from changeStatus() — shares the same @Transactional scope so that
     * if the status change rolls back, this notification also rolls back (NOTIF-02, APPROBATION-04).
     *
     * Message wording by final status (D-12 for VALIDEE, D-04 for REFUSEE, generic otherwise):
     *  - VALIDEE:  "Votre demande #[id] a été approuvée. Votre crédit est actif." (D-12)
     *  - REFUSEE:  "Votre demande #[id] a été refusée. Motif : [reason]." (D-04)
     *  - Other:    "Votre demande #[id] est passée au statut [status]." (Phase 4 generic wording)
     *
     * @param demand          the request whose status was just changed
     * @param rejectionReason the rejection reason (non-null only when demand.getStatus() == REFUSEE)
     */
    private void createStatusChangeNotification(DemandeCredit demand, String rejectionReason) {
        Notification notification = new Notification();
        notification.setRecipient(demand.getClient()); // Client extends Utilisateur — assignable

        String message;
        if (demand.getStatus() == DemandeCredit.Status.VALIDEE) {
            message = String.format(
                    "Votre demande #%d a été approuvée. Votre crédit est actif.", demand.getId());
        } else if (demand.getStatus() == DemandeCredit.Status.REFUSEE) {
            message = String.format(
                    "Votre demande #%d a été refusée. Motif : %s.", demand.getId(), rejectionReason);
        } else {
            message = String.format(
                    "Votre demande #%d est passée au statut %s.",
                    demand.getId(), demand.getStatus().name());
        }

        notification.setMessage(message);
        notification.setType("STATUS_CHANGE");
        notification.setRead(false);
        notificationRepository.save(notification);
    }
}

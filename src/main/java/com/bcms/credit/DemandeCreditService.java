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
import com.bcms.entity.DemandeCredit;
import com.bcms.entity.LoanType;
import com.bcms.entity.Notification;
import com.bcms.exception.IllegalStatusTransitionException;
import com.bcms.exception.ResourceNotFoundException;
import com.bcms.loantype.LoanTypeRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service for the full loan request lifecycle (DEMANDE-01 through DEMANDE-09).
 *
 * Security model:
 *  - Client methods scope results to the authenticated client's own requests.
 *    Non-owned requests return 404 (not 403) to hide existence (T-04-04, D-05).
 *  - Advisor methods scope results to requests from the advisor's assigned clients
 *    via the join path: DemandeCredit → client → chargeClientele.id = advisorId.
 *    Non-scoped requests return 404 (T-04-05).
 *
 * Transaction strategy (OSIV OFF — spring.jpa.open-in-view=false):
 *  - All write methods: @Transactional (default propagation REQUIRED)
 *  - All read methods:  @Transactional(readOnly = true)
 *  - All entity→DTO mapping via demandeCreditMapper happens INSIDE the transaction
 *    so that LAZY associations (client, loanType) can be accessed without
 *    LazyInitializationException (RESEARCH Pitfall 2, Pattern 2).
 *
 * Notification atomicity (NOTIF-02, DEMANDE-09):
 *  - notificationRepository.save() is called inside changeStatus() —
 *    the same @Transactional method as the status update.
 *  - Same propagation = REQUIRED guarantees: if the status change rolls back,
 *    the notification also rolls back (no phantom notifications).
 *
 * Constructor injection — no @Autowired field injection (CLAUDE.md).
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

    public DemandeCreditService(
            DemandeCreditRepository demandeCreditRepository,
            CommentaireRepository commentaireRepository,
            NotificationRepository notificationRepository,
            ChargeClienteleRepository chargeClienteleRepository,
            LoanTypeRepository loanTypeRepository,
            DemandeCreditMapper demandeCreditMapper,
            ClientRepository clientRepository) {
        this.demandeCreditRepository = demandeCreditRepository;
        this.commentaireRepository = commentaireRepository;
        this.notificationRepository = notificationRepository;
        this.chargeClienteleRepository = chargeClienteleRepository;
        this.loanTypeRepository = loanTypeRepository;
        this.demandeCreditMapper = demandeCreditMapper;
        this.clientRepository = clientRepository;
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
     * Change the status of a loan request (DEMANDE-06, DEMANDE-07, DEMANDE-09, D-08, D-09).
     *
     * Status machine: only EN_ATTENTE → EN_ANALYSE is valid in Phase 4.
     * Any other combination (source or target) throws IllegalStatusTransitionException → 422.
     *
     * Scope check: the request's client must be assigned to the advisor identified by advisorId.
     * If not, returns 404 (not 403) to hide request existence (T-04-05).
     *
     * Notification: createStatusChangeNotification() is called in the same @Transactional
     * method — atomicity with the status update is guaranteed (NOTIF-02, DEMANDE-09).
     *
     * @param advisorId  the authenticated advisor's ID
     * @param requestId  the request to update (untrusted path parameter)
     * @param newStatus  the target status (only EN_ANALYSE is valid from EN_ATTENTE)
     * @return updated DemandeCreditResponse with the new status
     * @throws ResourceNotFoundException         if not found or not in advisor's portfolio (404-not-403)
     * @throws IllegalStatusTransitionException  if the transition is not EN_ATTENTE → EN_ANALYSE (422)
     */
    @Transactional
    public DemandeCreditResponse changeStatus(
            Long advisorId, Long requestId, DemandeCredit.Status newStatus) {

        DemandeCredit demand = demandeCreditRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Loan request not found: " + requestId));

        // Scope check: advisor can only modify requests of their assigned clients (T-04-05)
        if (!demand.getClient().getChargeClientele().getId().equals(advisorId)) {
            throw new ResourceNotFoundException("Loan request not found: " + requestId);
        }

        // Phase 4 status machine: only EN_ATTENTE → EN_ANALYSE (D-08, DEMANDE-07)
        DemandeCredit.Status current = demand.getStatus();
        if (current != DemandeCredit.Status.EN_ATTENTE
                || newStatus != DemandeCredit.Status.EN_ANALYSE) {
            throw new IllegalStatusTransitionException(
                    String.format("Illegal transition: %s → %s", current, newStatus));
        }

        demand.setStatus(newStatus);

        // Notification in same transaction as status change (NOTIF-02, DEMANDE-09)
        createStatusChangeNotification(demand);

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
     * if the status change rolls back, this notification also rolls back (NOTIF-02).
     *
     * Message wording follows the decision note in CONTEXT.md §Claude's Discretion:
     * "Votre demande #[id] est passée au statut [newStatus]."
     *
     * @param demand the request whose status was just changed (demand.getClient() is the recipient)
     */
    private void createStatusChangeNotification(DemandeCredit demand) {
        Notification notification = new Notification();
        notification.setRecipient(demand.getClient()); // Client extends Utilisateur — assignable
        notification.setMessage(String.format(
                "Votre demande #%d est passée au statut %s.",
                demand.getId(), demand.getStatus().name()));
        notification.setType("STATUS_CHANGE");
        notification.setRead(false);
        notificationRepository.save(notification);
    }
}

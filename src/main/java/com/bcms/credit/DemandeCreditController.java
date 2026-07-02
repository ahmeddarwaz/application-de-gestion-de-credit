package com.bcms.credit;

import com.bcms.credit.dto.AddCommentRequest;
import com.bcms.credit.dto.ChangeStatusRequest;
import com.bcms.credit.dto.CommentaireResponse;
import com.bcms.credit.dto.DemandeCreditResponse;
import com.bcms.credit.dto.DemandeCreditSummaryResponse;
import com.bcms.credit.dto.SubmitDemandeCreditRequest;
import com.bcms.entity.ChargeClientele;
import com.bcms.entity.Client;
import com.bcms.entity.DemandeCredit;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * REST controller for the loan request lifecycle.
 *
 * Base path: /api/v1
 *
 * CLIENT endpoints (ROLE_CLIENT — DEMANDE-01 through DEMANDE-04):
 *  POST  /api/v1/requests          — submit a new loan request
 *  GET   /api/v1/requests          — list own requests
 *  GET   /api/v1/requests/{id}     — get own request detail
 *
 * ADVISOR endpoints (ROLE_CHARGE — DEMANDE-05 through DEMANDE-09):
 *  GET   /api/v1/advisor/requests              — paginated filterable list (DEMANDE-05)
 *  PATCH /api/v1/advisor/requests/{id}/status  — status change (DEMANDE-06, DEMANDE-07, DEMANDE-09)
 *  POST  /api/v1/advisor/requests/{id}/comments — add comment (DEMANDE-08)
 *
 * Role guards:
 *  @PreAuthorize("hasRole('CLIENT')") — client-only paths
 *  @PreAuthorize("hasRole('CHARGE')") — advisor-only paths
 *
 * Authentication principal:
 *  @AuthenticationPrincipal Client client — safe because ROLE_CLIENT guard fires first
 *  @AuthenticationPrincipal ChargeClientele advisor — safe because ROLE_CHARGE guard fires first
 *
 * No try/catch — all exceptions propagate to GlobalExceptionHandler:
 *  ResourceNotFoundException → 404
 *  IllegalStatusTransitionException → 422
 *  MethodArgumentNotValidException (@Valid failure) → 400
 *  AccessDeniedException (@PreAuthorize failure) → 403
 *
 * LocalDate → OffsetDateTime conversion for date filters (RESEARCH Pitfall 5):
 *  fromDate: start-of-day UTC
 *  toDate:   next-day start-of-day UTC (exclusive upper bound)
 *
 * Constructor injection — no @Autowired field injection (CLAUDE.md).
 * All imports are jakarta.* (never javax.*).
 */
@RestController
@RequestMapping("/api/v1")
public class DemandeCreditController {

    private final DemandeCreditService demandeCreditService;

    public DemandeCreditController(DemandeCreditService demandeCreditService) {
        this.demandeCreditService = demandeCreditService;
    }

    // ─── CLIENT ENDPOINTS ─────────────────────────────────────────────────────

    /**
     * Submit a new loan request (DEMANDE-01, DEMANDE-02).
     *
     * Returns HTTP 201 Created with full DemandeCreditResponse (status = EN_ATTENTE).
     * @Valid triggers Bean Validation on SubmitDemandeCreditRequest fields.
     *
     * @param client the authenticated client (from JWT; safe because ROLE_CLIENT guard)
     * @param req    validated request body
     * @return 201 Created with DemandeCreditResponse (status EN_ATTENTE)
     */
    @PostMapping("/requests")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<DemandeCreditResponse> submitRequest(
            @AuthenticationPrincipal Client client,
            @Valid @RequestBody SubmitDemandeCreditRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(demandeCreditService.submit(client.getId(), req));
    }

    /**
     * Return the authenticated client's own list of loan requests (DEMANDE-03, D-05).
     *
     * Scoped to the authenticated client's ID — no cross-client data leakage.
     *
     * @param client the authenticated client (from JWT)
     * @return 200 OK with list of DemandeCreditSummaryResponse
     */
    @GetMapping("/requests")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<List<DemandeCreditSummaryResponse>> listOwnRequests(
            @AuthenticationPrincipal Client client) {
        return ResponseEntity.ok(demandeCreditService.listOwnRequests(client.getId()));
    }

    /**
     * Return the full detail of a specific loan request owned by the authenticated client (DEMANDE-04, D-05).
     *
     * Returns 404 if the request does not exist or belongs to another client (T-04-04: 404-not-403).
     *
     * @param client the authenticated client (from JWT)
     * @param id     the request ID (untrusted path parameter)
     * @return 200 OK with DemandeCreditResponse, or 404 if not owned
     */
    @GetMapping("/requests/{id}")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<DemandeCreditResponse> getOwnRequest(
            @AuthenticationPrincipal Client client,
            @PathVariable Long id) {
        return ResponseEntity.ok(demandeCreditService.getOwnRequest(client.getId(), id));
    }

    // ─── ADVISOR ENDPOINTS ────────────────────────────────────────────────────

    /**
     * Return a paginated, filterable list of loan requests from the advisor's assigned clients
     * (DEMANDE-05, D-06, D-07, T-04-05).
     *
     * All filter parameters are optional. Accepts date filters as ISO date strings (yyyy-MM-dd)
     * and converts them to OffsetDateTime at midnight UTC before passing to the service
     * (RESEARCH Pitfall 5: createdAt is OffsetDateTime in the DB; LocalDate comparison would fail).
     *
     * toDate is converted to next-day midnight UTC so that ?toDate=2026-01-31 includes all
     * requests created on 2026-01-31 (end-of-day inclusive behaviour).
     *
     * @param advisor    the authenticated advisor (from JWT; safe because ROLE_CHARGE guard)
     * @param status     optional status filter
     * @param clientId   optional exact client ID filter (D-07: numeric, not name LIKE)
     * @param fromDate   optional lower bound on createdAt (ISO date)
     * @param toDate     optional upper bound on createdAt (ISO date, inclusive)
     * @param pageable   pagination params; defaults page=0, size=20
     * @return 200 OK with Page<DemandeCreditSummaryResponse>
     */
    @GetMapping("/advisor/requests")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<Page<DemandeCreditSummaryResponse>> listAdvisorRequests(
            @AuthenticationPrincipal ChargeClientele advisor,
            @RequestParam(required = false) DemandeCredit.Status status,
            @RequestParam(required = false) Long clientId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @PageableDefault(page = 0, size = 20) Pageable pageable) {

        // Convert LocalDate to OffsetDateTime midnight UTC (RESEARCH Pitfall 5)
        OffsetDateTime from = fromDate != null
                ? fromDate.atStartOfDay().atOffset(ZoneOffset.UTC)
                : null;
        OffsetDateTime to = toDate != null
                ? toDate.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC)
                : null;

        return ResponseEntity.ok(
                demandeCreditService.listByAdvisor(advisor.getId(), status, clientId, from, to, pageable));
    }

    /**
     * Change the status of a loan request (DEMANDE-06, DEMANDE-07, DEMANDE-09, D-09).
     *
     * Only EN_ATTENTE → EN_ANALYSE is valid in Phase 4.
     * Any other transition throws IllegalStatusTransitionException → 422.
     * A notification is created for the client in the same transaction (NOTIF-02).
     *
     * @param advisor the authenticated advisor (from JWT)
     * @param id      the target loan request ID
     * @param body    validated request body with target status
     * @return 200 OK with updated DemandeCreditResponse
     */
    @PatchMapping("/advisor/requests/{id}/status")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<DemandeCreditResponse> changeStatus(
            @AuthenticationPrincipal ChargeClientele advisor,
            @PathVariable Long id,
            @Valid @RequestBody ChangeStatusRequest body) {
        return ResponseEntity.ok(
                demandeCreditService.changeStatus(advisor.getId(), id, body.getStatus(), null));
    }

    /**
     * Add a text comment to a loan request (DEMANDE-08, D-10).
     *
     * Returns HTTP 201 Created with CommentaireResponse (id, text, advisorId, createdAt).
     * Scope-checked: the request's client must be assigned to the advisor (T-04-05, 404-not-403).
     *
     * @param advisor the authenticated advisor (from JWT)
     * @param id      the target loan request ID
     * @param body    validated request body with comment text
     * @return 201 Created with CommentaireResponse
     */
    @PostMapping("/advisor/requests/{id}/comments")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<CommentaireResponse> addComment(
            @AuthenticationPrincipal ChargeClientele advisor,
            @PathVariable Long id,
            @Valid @RequestBody AddCommentRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(demandeCreditService.addComment(advisor.getId(), id, body));
    }
}

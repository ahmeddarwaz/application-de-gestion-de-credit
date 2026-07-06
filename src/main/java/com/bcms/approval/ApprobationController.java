package com.bcms.approval;

import com.bcms.approval.dto.RejectRequest;
import com.bcms.credit.DemandeCreditService;
import com.bcms.credit.dto.DemandeCreditResponse;
import com.bcms.entity.ChargeClientele;
import com.bcms.entity.DemandeCredit;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing advisor approve/reject endpoints (APPROBATION-01, APPROBATION-03, D-08).
 *
 * Base path: /api/v1/loan-requests
 *
 * Endpoints (ROLE_CHARGE only — T-05-03):
 *  POST /api/v1/loan-requests/{id}/approve — approve an EN_ANALYSE request (APPROBATION-01)
 *  POST /api/v1/loan-requests/{id}/reject  — reject an EN_ANALYSE request with a mandatory reason (APPROBATION-03)
 *
 * Role guard: @PreAuthorize("hasRole('CHARGE')") on both endpoints blocks ROLE_CLIENT from
 * approving or rejecting (T-05-03: Elevation of Privilege).
 *
 * Scope enforcement (T-05-04): delegated to DemandeCreditService.changeStatus() which throws
 * ResourceNotFoundException (404-not-403) when the request does not belong to the advisor's portfolio.
 *
 * No try/catch — all exceptions propagate to GlobalExceptionHandler:
 *  ResourceNotFoundException          → 404
 *  UnprocessableEntityException       → 422 (blank/absent rejection reason, illegal transition)
 *  IllegalStatusTransitionException   → 422 (double approval, wrong source status)
 *  MethodArgumentNotValidException    → 400 (@Size on RejectRequest.reason — over-length only)
 *  AccessDeniedException              → 403 (@PreAuthorize failure)
 *
 * Constructor injection only — no @Autowired field injection (CLAUDE.md).
 * All imports are jakarta.* (never javax.*).
 */
@RestController
@RequestMapping("/api/v1/loan-requests")
public class ApprobationController {

    private final DemandeCreditService demandeCreditService;

    public ApprobationController(DemandeCreditService demandeCreditService) {
        this.demandeCreditService = demandeCreditService;
    }

    /**
     * Approve an EN_ANALYSE loan request, creating a Credit and repayment schedule atomically (APPROBATION-01).
     *
     * Calls changeStatus with Status.VALIDEE and null rejectionReason.
     * Atomic: Credit creation + Echeancier generation + client notification all commit together (D-10, APPROBATION-02).
     *
     * @param advisor the authenticated advisor (from JWT; safe because ROLE_CHARGE guard)
     * @param id      the loan request ID (untrusted path parameter)
     * @return 200 OK with updated DemandeCreditResponse (status VALIDEE)
     */
    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<DemandeCreditResponse> approve(
            @AuthenticationPrincipal ChargeClientele advisor,
            @PathVariable Long id) {
        return ResponseEntity.ok(
                demandeCreditService.changeStatus(advisor.getId(), id, DemandeCredit.Status.VALIDEE, null));
    }

    /**
     * Reject an EN_ANALYSE loan request with a mandatory advisor-provided reason (APPROBATION-03).
     *
     * Presence of the reason is enforced solely at the service layer: a null or blank reason
     * reaches DemandeCreditService.changeStatus(), which throws UnprocessableEntityException →
     * HTTP 422 (T-05-05). RejectRequest.reason's @Size(max = 2000) only bounds length — an
     * over-length reason still fails Bean Validation and returns HTTP 400 (TECH-01).
     *
     * @param advisor the authenticated advisor (from JWT; safe because ROLE_CHARGE guard)
     * @param id      the loan request ID (untrusted path parameter)
     * @param req     validated request body containing the mandatory rejection reason
     * @return 200 OK with updated DemandeCreditResponse (status REFUSEE)
     */
    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<DemandeCreditResponse> reject(
            @AuthenticationPrincipal ChargeClientele advisor,
            @PathVariable Long id,
            @Valid @RequestBody RejectRequest req) {
        return ResponseEntity.ok(
                demandeCreditService.changeStatus(
                        advisor.getId(), id, DemandeCredit.Status.REFUSEE, req.getReason()));
    }
}

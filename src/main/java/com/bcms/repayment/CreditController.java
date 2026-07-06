package com.bcms.repayment;

import com.bcms.entity.ChargeClientele;
import com.bcms.entity.Client;
import com.bcms.repayment.dto.CreditResponse;
import com.bcms.repayment.dto.CreditSummaryResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller exposing the approved-credit read model (ECHEANCIER-04, ECHEANCIER-05).
 *
 * Base path: /api/v1
 *
 * CLIENT endpoints (ROLE_CLIENT — ECHEANCIER-04):
 *  GET /api/v1/credits       — list own credits
 *  GET /api/v1/credits/{id}  — own credit detail
 *
 * ADVISOR endpoints (ROLE_CHARGE — ECHEANCIER-05):
 *  GET /api/v1/advisor/credits       — list portfolio credits
 *  GET /api/v1/advisor/credits/{id}  — portfolio credit detail
 *
 * No try/catch — all exceptions propagate to GlobalExceptionHandler:
 *  ResourceNotFoundException -> 404
 *  AccessDeniedException (@PreAuthorize failure) -> 403
 *
 * Constructor injection — no @Autowired field injection (CLAUDE.md).
 * All imports are jakarta.* / Spring namespaces (never javax.*).
 */
@RestController
@RequestMapping("/api/v1")
public class CreditController {

    private final CreditService creditService;

    public CreditController(CreditService creditService) {
        this.creditService = creditService;
    }

    /**
     * Return the authenticated client's own list of credits (ECHEANCIER-04).
     *
     * @param client the authenticated client (from JWT; safe because ROLE_CLIENT guard)
     * @return 200 OK with list of CreditSummaryResponse
     */
    @GetMapping("/credits")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<List<CreditSummaryResponse>> listOwnCredits(
            @AuthenticationPrincipal Client client) {
        return ResponseEntity.ok(creditService.listByClient(client.getId()));
    }

    /**
     * Return the full detail of a credit owned by the authenticated client (ECHEANCIER-04).
     *
     * Returns 404 if the credit does not exist or belongs to another client (T-05-08).
     *
     * @param client the authenticated client (from JWT)
     * @param id     the credit ID (untrusted path parameter)
     * @return 200 OK with CreditResponse, or 404 if not owned
     */
    @GetMapping("/credits/{id}")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<CreditResponse> getOwnCredit(
            @AuthenticationPrincipal Client client,
            @PathVariable Long id) {
        return ResponseEntity.ok(creditService.getByClient(client.getId(), id));
    }

    /**
     * Return the advisor's portfolio list of credits (ECHEANCIER-05).
     *
     * @param advisor the authenticated advisor (from JWT; safe because ROLE_CHARGE guard)
     * @return 200 OK with list of CreditSummaryResponse
     */
    @GetMapping("/advisor/credits")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<List<CreditSummaryResponse>> listAdvisorCredits(
            @AuthenticationPrincipal ChargeClientele advisor) {
        return ResponseEntity.ok(creditService.listByAdvisor(advisor.getId()));
    }

    /**
     * Return the full detail of a credit in the advisor's portfolio (ECHEANCIER-05).
     *
     * Returns 404 if the credit does not exist or is out of the advisor's portfolio (T-05-09).
     *
     * @param advisor the authenticated advisor (from JWT)
     * @param id      the credit ID (untrusted path parameter)
     * @return 200 OK with CreditResponse, or 404 if out of portfolio
     */
    @GetMapping("/advisor/credits/{id}")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<CreditResponse> getAdvisorCredit(
            @AuthenticationPrincipal ChargeClientele advisor,
            @PathVariable Long id) {
        return ResponseEntity.ok(creditService.getByAdvisor(advisor.getId(), id));
    }
}

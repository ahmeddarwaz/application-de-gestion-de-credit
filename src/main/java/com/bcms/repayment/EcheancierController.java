package com.bcms.repayment;

import com.bcms.entity.ChargeClientele;
import com.bcms.entity.Client;
import com.bcms.repayment.dto.EcheancierResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing the full repayment schedule read model (ECHEANCIER-04, ECHEANCIER-05).
 *
 * Base path: /api/v1
 *
 * CLIENT endpoint (ROLE_CLIENT — ECHEANCIER-04):
 *  GET /api/v1/credits/{id}/schedule  — own credit's full schedule
 *
 * ADVISOR endpoint (ROLE_CHARGE — ECHEANCIER-05):
 *  GET /api/v1/advisor/credits/{id}/schedule  — portfolio credit's full schedule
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
public class EcheancierController {

    private final EcheancierService echeancierService;

    public EcheancierController(EcheancierService echeancierService) {
        this.echeancierService = echeancierService;
    }

    /**
     * Return the full repayment schedule for a credit owned by the authenticated client
     * (ECHEANCIER-04).
     *
     * Returns 404 if the credit does not exist or belongs to another client (T-05-08).
     *
     * @param client the authenticated client (from JWT)
     * @param id     the credit ID (untrusted path parameter)
     * @return 200 OK with EcheancierResponse, or 404 if not owned
     */
    @GetMapping("/credits/{id}/schedule")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<EcheancierResponse> getOwnSchedule(
            @AuthenticationPrincipal Client client,
            @PathVariable Long id) {
        return ResponseEntity.ok(echeancierService.getOwnSchedule(client.getId(), id));
    }

    /**
     * Return the full repayment schedule for a credit in the advisor's portfolio
     * (ECHEANCIER-05).
     *
     * Returns 404 if the credit does not exist or is out of the advisor's portfolio (T-05-09).
     *
     * @param advisor the authenticated advisor (from JWT)
     * @param id      the credit ID (untrusted path parameter)
     * @return 200 OK with EcheancierResponse, or 404 if out of portfolio
     */
    @GetMapping("/advisor/credits/{id}/schedule")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<EcheancierResponse> getAdvisorSchedule(
            @AuthenticationPrincipal ChargeClientele advisor,
            @PathVariable Long id) {
        return ResponseEntity.ok(echeancierService.getAdvisorSchedule(advisor.getId(), id));
    }
}

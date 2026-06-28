package com.bcms.advisor;

import com.bcms.client.dto.ClientProfileResponse;
import com.bcms.client.dto.ClientSummaryResponse;
import com.bcms.entity.ChargeClientele;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for ROLE_CHARGE (advisor) read access to assigned clients.
 *
 * Endpoints per D-05 and D-08:
 *  GET /api/v1/advisor/clients           — paginated list of assigned clients (USER-04)
 *  GET /api/v1/advisor/clients/{clientId} — full profile of an assigned client (USER-03, D-08)
 *
 * Both endpoints are gated by @PreAuthorize("hasRole('CHARGE')") — T-03-06.
 * @AuthenticationPrincipal ChargeClientele cast is safe because the role guard
 * guarantees only ROLE_CHARGE tokens reach these handlers.
 *
 * No try/catch in controller — ResourceNotFoundException propagates to GlobalExceptionHandler
 * which maps it to 404 ProblemDetail (Plan 03-01 infrastructure).
 *
 * Constructor injection only — no @Autowired field injection (CLAUDE.md).
 * All imports are jakarta-free; Spring namespaces only (never javax.*).
 */
@RestController
@RequestMapping("/api/v1/advisor")
public class AdvisorController {

    private final AdvisorService advisorService;

    public AdvisorController(AdvisorService advisorService) {
        this.advisorService = advisorService;
    }

    /**
     * Return a paginated list of clients assigned to the authenticated advisor (USER-04, D-05).
     *
     * Pagination defaults: page=0, size=20 (D-05).
     * The returned Page preserves totalElements, totalPages, and content from AdvisorService.
     * Unassigned clients are excluded by the underlying derived query (D-11).
     *
     * @param advisor  the authenticated advisor principal (ROLE_CHARGE)
     * @param pageable pagination parameters; @PageableDefault applies when absent from request
     * @return 200 with Page<ClientSummaryResponse>
     */
    @GetMapping("/clients")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<Page<ClientSummaryResponse>> getAssignedClients(
            @AuthenticationPrincipal ChargeClientele advisor,
            @PageableDefault(page = 0, size = 20) Pageable pageable) {
        return ResponseEntity.ok(advisorService.getAssignedClients(advisor.getId(), pageable));
    }

    /**
     * Return the full profile of an assigned client (USER-03, D-08).
     *
     * Advisors see the full ClientProfileResponse including financial fields (D-08).
     * A client not assigned to this advisor resolves to 404 — not 403 —
     * to hide client existence from unauthorized advisors (T-03-04, T-03-05).
     *
     * @param advisor  the authenticated advisor principal (ROLE_CHARGE)
     * @param clientId the target client's ID (untrusted path parameter)
     * @return 200 with ClientProfileResponse, or 404 if not found/not assigned
     */
    @GetMapping("/clients/{clientId}")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<ClientProfileResponse> getClientProfile(
            @AuthenticationPrincipal ChargeClientele advisor,
            @PathVariable Long clientId) {
        return ResponseEntity.ok(advisorService.getClientProfile(advisor.getId(), clientId));
    }
}

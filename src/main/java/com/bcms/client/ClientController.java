package com.bcms.client;

import com.bcms.client.dto.ClientProfileResponse;
import com.bcms.client.dto.PatchFinancialRequest;
import com.bcms.client.dto.PatchPersonalRequest;
import com.bcms.entity.Client;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for client self-service profile endpoints (D-04).
 *
 * Base path: /api/v1/clients
 *
 * All endpoints require ROLE_CLIENT — prevents advisors or admins from accessing
 * the self-service profile path (T-03-01). The role guard ensures that the
 * principal cast to Client is safe: non-CLIENT tokens are blocked by @PreAuthorize
 * before the method body runs.
 *
 * No try/catch in this controller — all exceptions propagate to GlobalExceptionHandler:
 *  ResourceNotFoundException (client not found) → 404
 *  MethodArgumentNotValidException (@Valid failure) → 400
 *  AccessDeniedException (@PreAuthorize failure) → 403
 *
 * OSIV is OFF: all entity-to-DTO mapping happens inside @Transactional service methods.
 * The controller receives only DTO values (no managed entities).
 *
 * Constructor injection only (no @Autowired field — PATTERNS.md).
 * All imports are jakarta.* (never javax.*).
 */
@RestController
@RequestMapping("/api/v1/clients")
public class ClientController {

    private final ClientService clientService;

    public ClientController(ClientService clientService) {
        this.clientService = clientService;
    }

    /**
     * Return the full profile of the authenticated client (USER-01, D-07).
     *
     * clientId is taken from the JWT principal — no path parameter. A client
     * can never read another client's profile through this endpoint (T-03-01).
     *
     * @param client injected by Spring Security from the JWT principal
     * @return 200 OK with ClientProfileResponse
     */
    @GetMapping("/me")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ClientProfileResponse> getMyProfile(
            @AuthenticationPrincipal Client client) {
        return ResponseEntity.ok(clientService.getMyProfile(client.getId()));
    }

    /**
     * Apply a partial update to the client's personal fields (USER-01, D-09).
     *
     * @param client  injected JWT principal (client identity)
     * @param request nullable personal fields to patch; @Valid triggers @Size checks
     * @return 200 OK with full ClientProfileResponse after update
     */
    @PatchMapping("/me/personal")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ClientProfileResponse> patchPersonal(
            @AuthenticationPrincipal Client client,
            @Valid @RequestBody PatchPersonalRequest request) {
        return ResponseEntity.ok(clientService.updatePersonal(client.getId(), request));
    }

    /**
     * Apply a partial update to the client's financial fields (USER-02, D-09).
     *
     * @param client  injected JWT principal (client identity)
     * @param request nullable financial fields to patch; @Valid triggers @DecimalMin/@Size checks
     * @return 200 OK with full ClientProfileResponse after update
     */
    @PatchMapping("/me/financial")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ClientProfileResponse> patchFinancial(
            @AuthenticationPrincipal Client client,
            @Valid @RequestBody PatchFinancialRequest request) {
        return ResponseEntity.ok(clientService.updateFinancial(client.getId(), request));
    }
}

package com.bcms.admin;

import com.bcms.admin.dto.CreateAdvisorRequest;
import com.bcms.auth.dto.AuthResponse;
import com.bcms.client.dto.ClientSummaryResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for ROLE_ADMIN endpoints — advisor creation and client assignment.
 *
 * Endpoints per D-06:
 *  POST /api/v1/admin/advisors                       — create advisor (USER-05)
 *  PUT  /api/v1/admin/clients/{clientId}/assign/{advisorId} — assign client (USER-06, D-10)
 *
 * Both endpoints require ROLE_ADMIN — T-03-07.
 * ROLE_CHARGE and ROLE_CLIENT tokens receive 403 (verified by ProfileSecurityTest).
 *
 * No try/catch in controller — exceptions propagate to GlobalExceptionHandler:
 *  BcmsException → 409 (duplicate email)
 *  ResourceNotFoundException → 404 (missing client or advisor)
 *
 * Constructor injection only — no @Autowired field injection (CLAUDE.md).
 * All imports are jakarta.* (never javax.*).
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    /**
     * Create a new ROLE_CHARGE advisor account (USER-05, D-06, D-12).
     *
     * Returns 201 CREATED with an AuthResponse containing a JWT the advisor can use
     * immediately. Role is always ROLE_CHARGE — the request DTO has no role field (T-03-08).
     *
     * @param request validated advisor creation payload
     * @return 201 with AuthResponse (token, type, expiresIn, role "ROLE_CHARGE")
     */
    @PostMapping("/advisors")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AuthResponse> createAdvisor(
            @Valid @RequestBody CreateAdvisorRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createAdvisor(request));
    }

    /**
     * Assign a client to an advisor (USER-06, D-06, D-10).
     *
     * Silent re-assign: re-assigning an already-assigned client is allowed (no 409).
     * Returns 200 with ClientSummaryResponse containing the updated assignedAdvisorId.
     *
     * @param clientId  the target client's ID
     * @param advisorId the destination advisor's ID
     * @return 200 with ClientSummaryResponse
     */
    @PutMapping("/clients/{clientId}/assign/{advisorId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ClientSummaryResponse> assignClient(
            @PathVariable Long clientId,
            @PathVariable Long advisorId) {
        return ResponseEntity.ok(adminService.assignClient(clientId, advisorId));
    }
}

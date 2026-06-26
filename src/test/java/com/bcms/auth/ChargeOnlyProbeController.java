package com.bcms.auth;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-only controller providing a CHARGE-only probe endpoint for security tests.
 *
 * Used exclusively by AuthControllerSecurityTest to drive the 403 path through
 * JwtAccessDeniedHandler / GlobalExceptionHandler.AccessDeniedException handler.
 * This class MUST NOT be part of production source — it lives in src/test/java.
 *
 * @WebMvcTest includes this via its controllers list alongside AuthController.
 */
@RestController
public class ChargeOnlyProbeController {

    /**
     * CHARGE-only endpoint — returns 403 for any non-CHARGE authenticated user.
     * The @PreAuthorize triggers Spring Security's method authorization check.
     */
    @GetMapping("/api/v1/test-probe/charge-only")
    @PreAuthorize("hasRole('CHARGE')")
    public String chargeOnlyEndpoint() {
        return "charge-only";
    }
}

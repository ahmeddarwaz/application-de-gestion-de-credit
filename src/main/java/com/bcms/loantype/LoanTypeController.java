package com.bcms.loantype;

import com.bcms.loantype.dto.LoanTypeResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller exposing loan type reference data (D-04).
 *
 * GET /api/v1/loan-types returns all seeded loan types so the simulation form
 * can populate the type selector and apply minAmount/maxAmount/defaultRate hints.
 *
 * No @PreAuthorize role restriction: any authenticated user (CLIENT or CHARGE)
 * can call this endpoint (D-04). The global security filter chain already requires
 * a valid JWT for non-public routes, so unauthenticated requests are rejected at
 * the filter layer before this controller is invoked.
 *
 * LoanTypeService is injected (not LoanTypeRepository) — mandatory layered architecture
 * (Controller → Service → Repository per CLAUDE.md).
 *
 * No try/catch — exceptions propagate to GlobalExceptionHandler.
 * Constructor injection only (no @Autowired field injection).
 * All imports are Spring namespaces only (never javax.*).
 */
@RestController
@RequestMapping("/api/v1/loan-types")
public class LoanTypeController {

    private final LoanTypeService loanTypeService;

    public LoanTypeController(LoanTypeService loanTypeService) {
        this.loanTypeService = loanTypeService;
    }

    /**
     * List all seeded loan types (D-04, SIM-01 prerequisite).
     *
     * @return 200 OK with the full list of LoanTypeResponse DTOs
     */
    @GetMapping
    public ResponseEntity<List<LoanTypeResponse>> listLoanTypes() {
        return ResponseEntity.ok(loanTypeService.listAll());
    }
}

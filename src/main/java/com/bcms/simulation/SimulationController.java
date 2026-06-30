package com.bcms.simulation;

import com.bcms.simulation.dto.SimulationRequest;
import com.bcms.simulation.dto.SimulationResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for the stateless loan simulation endpoint (D-03, SIM-01).
 *
 * POST /api/v1/simulation computes and returns a capital-constant repayment schedule
 * without persisting any entity. The simulation is a preview tool for clients choosing
 * loan parameters before submitting a formal loan request.
 *
 * No @PreAuthorize role restriction: any authenticated user can call this endpoint.
 * The security filter chain already requires a valid JWT for non-public routes.
 *
 * No try/catch — exceptions propagate to GlobalExceptionHandler:
 *  ResourceNotFoundException (loanType not found) → 404
 *  UnprocessableEntityException (bounds violation) → 422
 *  MethodArgumentNotValidException (@Valid failure on SimulationRequest) → 400
 *
 * @Valid fires before the service executes — Bean Validation rejects missing/invalid
 * fields before the service-layer bounds check runs (per Spring MVC @Valid semantics).
 *
 * Constructor injection only (no @Autowired field injection — CLAUDE.md).
 * All imports are jakarta.* (never javax.*).
 */
@RestController
@RequestMapping("/api/v1/simulation")
public class SimulationController {

    private final SimulationService simulationService;

    public SimulationController(SimulationService simulationService) {
        this.simulationService = simulationService;
    }

    /**
     * Compute a capital-constant repayment schedule preview (D-03, SIM-01, SIM-02, SIM-03).
     *
     * @param request validated simulation parameters (loanTypeId, amount, durationMonths, annualRate)
     * @return 200 OK with SimulationResponse containing the full N-installment schedule
     */
    @PostMapping
    public ResponseEntity<SimulationResponse> simulate(
            @Valid @RequestBody SimulationRequest request) {
        return ResponseEntity.ok(simulationService.simulate(request));
    }
}

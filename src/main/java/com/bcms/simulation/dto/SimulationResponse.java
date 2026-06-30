package com.bcms.simulation.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * Response envelope for POST /api/v1/simulation (D-03, SIM-01).
 *
 * Wraps the full period-by-period schedule with the echoed request parameters
 * so the Angular form can display the simulation parameters alongside the table.
 *
 * No entity is persisted — this DTO is constructed in memory by SimulationService
 * and returned directly in the HTTP response (D-03 stateless design).
 *
 * @Data @Builder: safe on DTO; no JPA entity (CLAUDE.md).
 */
@Data
@Builder
public class SimulationResponse {

    /** The full capital-constant repayment schedule (N entries for N periods). */
    private List<SimulationInstallmentResponse> schedule;

    /** Echoed request fields so clients can correlate response to their request. */
    private Long loanTypeId;
    private BigDecimal amount;
    private Integer durationMonths;
    private BigDecimal annualRate;
}

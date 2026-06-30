package com.bcms.simulation.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * Request body for POST /api/v1/simulation (D-01, D-03).
 *
 * All four fields are mandatory — the server never auto-applies LoanType.defaultRate
 * (D-01: rate is always explicit in the request body).
 *
 * Validation annotations:
 *  @NotNull / @DecimalMin / @Min fire via @Valid in SimulationController BEFORE the
 *  service-layer bounds check runs. Spring MVC returns 400 with a violations map on failure.
 *
 * @Data is safe on DTOs (no JPA entity identity issues — CLAUDE.md).
 * All imports are jakarta.* (never javax.*).
 */
@Data
public class SimulationRequest {

    /** ID of the selected LoanType — used for bounds validation (D-02). */
    @NotNull
    private Long loanTypeId;

    /** Loan amount requested by the client (must be positive, further validated in service against LoanType bounds). */
    @NotNull
    @DecimalMin("0.01")
    private BigDecimal amount;

    /** Number of monthly installments (positive integer, further validated against LoanType.maxDurationMonths). */
    @NotNull
    @Min(1)
    private Integer durationMonths;

    /**
     * Annual interest rate (e.g., 6.00 for 6%) provided explicitly by the caller (D-01).
     * LoanType.defaultRate is a suggested pre-fill value for the form; the API uses this field.
     */
    @NotNull
    @DecimalMin("0.01")
    private BigDecimal annualRate;
}

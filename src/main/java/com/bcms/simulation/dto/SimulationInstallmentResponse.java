package com.bcms.simulation.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Single period entry in the capital-constant repayment schedule (SIM-03).
 *
 * Fields match the period-by-period breakdown mandated by SIM-03:
 *  - installmentNumber: 1-based period index
 *  - dueDate: LocalDate.now().plusMonths(installmentNumber) — projected date (stateless)
 *  - principal: fixed per-period capital repayment (amount / N, HALF_UP, last absorbs rounding)
 *  - interest: remainingBalance * monthlyRate (HALF_UP to 2 decimal places)
 *  - totalPayment: principal + interest (no separate rounding — exact sum of the two)
 *  - remainingBalance: balance after this period's principal deduction (>= 0 enforced)
 *
 * @Data @Builder: safe on DTO; no JPA entity (CLAUDE.md).
 * All amounts are BigDecimal — no double/float (CLAUDE.md TECH-03).
 */
@Data
@Builder
public class SimulationInstallmentResponse {

    private Integer installmentNumber;
    private LocalDate dueDate;
    private BigDecimal principal;
    private BigDecimal interest;
    private BigDecimal totalPayment;
    private BigDecimal remainingBalance;
}

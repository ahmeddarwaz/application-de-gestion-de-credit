package com.bcms.loantype.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * Response DTO for loan type reference data (D-04, GET /api/v1/loan-types).
 *
 * Exposes all display fields needed by the simulation form:
 *  - code / label for type selection
 *  - defaultRate as a suggested pre-fill value for the annualRate field (D-01)
 *  - minAmount / maxAmount / maxDurationMonths for client-side form validation hints
 *
 * @Data is safe on DTOs (no JPA entity identity issues — see CLAUDE.md).
 * @Builder enables inline mapping in LoanTypeService without MapStruct overhead
 * (loan types are eagerly-loaded reference data; no LAZY associations).
 */
@Data
@Builder
public class LoanTypeResponse {

    private Long id;
    private String code;
    private String label;
    private BigDecimal defaultRate;
    private BigDecimal minAmount;
    private BigDecimal maxAmount;
    private Integer maxDurationMonths;
}

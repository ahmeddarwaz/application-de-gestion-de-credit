package com.bcms.credit.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * Request DTO for client loan request submission (DEMANDE-01).
 *
 * All mandatory fields use @NotNull; amount uses @DecimalMin("0.01") to ensure
 * the amount is a positive value. durationMonths uses @Min(1) — at least one
 * repayment period required. purpose is optional.
 *
 * @Data is safe on DTOs (not on JPA entities — see CLAUDE.md).
 * All imports are jakarta.* (never javax.*).
 */
@Data
public class SubmitDemandeCreditRequest {

    /** ID of the loan type selected by the client (foreign key to loan_type). */
    @NotNull
    private Long loanTypeId;

    /** Requested loan amount in EURO; must be positive (BigDecimal for financial math — TECH-03). */
    @NotNull
    @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    private BigDecimal amount;

    /** Loan duration in months; must be at least 1 month. */
    @NotNull
    @Min(value = 1, message = "Duration must be at least 1 month")
    private Integer durationMonths;

    /** Optional free-text purpose/description for the loan (max 1000 chars). */
    @Size(max = 1000, message = "Purpose must not exceed 1000 characters")
    private String purpose;
}

package com.bcms.repayment.dto;

import com.bcms.entity.Echeance;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Single installment line within a repayment schedule response.
 *
 * Returned as an element of EcheancierResponse.echeances (ECHEANCIER-04, ECHEANCIER-05).
 * All fields are scalar/BigDecimal/enum — safe to serialize outside the Hibernate session.
 *
 * @Data @Builder is the standard response DTO pattern in this codebase.
 * All imports are java.* / java.time.* (no javax.*).
 */
@Data
@Builder
public class EcheanceResponse {

    private Long id;
    private Integer sequenceNumber;
    private OffsetDateTime dueDate;
    private BigDecimal principalAmount;
    private BigDecimal interestAmount;
    private BigDecimal totalPayment;
    private BigDecimal remainingBalance;
    private Echeance.Status status;
}

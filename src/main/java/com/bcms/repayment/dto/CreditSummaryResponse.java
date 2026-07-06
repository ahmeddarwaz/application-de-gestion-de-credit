package com.bcms.repayment.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Compact credit list-view response (ECHEANCIER-04, ECHEANCIER-05).
 *
 * Returned by:
 *  - GET /api/v1/credits          (client own list)
 *  - GET /api/v1/advisor/credits  (advisor portfolio list)
 *
 * Omits annualRate, startDate, totalCost compared to CreditResponse — list view only.
 * All nested entity fields are flattened to scalar values so this DTO can be
 * serialized without any open Hibernate session (OSIV is OFF).
 *
 * @Data @Builder is the standard response DTO pattern in this codebase.
 * All imports are java.* / java.time.* (no javax.*).
 */
@Data
@Builder
public class CreditSummaryResponse {

    private Long id;

    /** Flattened from Credit.demandeCredit (LAZY — resolved inside @Transactional). */
    private Long demandeCreditId;
    private Long clientId;
    private String clientFullName;

    private String loanType;
    private BigDecimal principalAmount;
    private Integer totalInstallments;

    private OffsetDateTime createdAt;
}

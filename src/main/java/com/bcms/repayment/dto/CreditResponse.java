package com.bcms.repayment.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Full credit detail response (ECHEANCIER-04, ECHEANCIER-05).
 *
 * Returned by:
 *  - GET /api/v1/credits/{id}          (client own detail)
 *  - GET /api/v1/advisor/credits/{id}  (advisor portfolio detail)
 *
 * All nested entity fields are flattened to scalar values so this DTO can be
 * serialized without any open Hibernate session (OSIV is OFF). The mapper
 * reads demandeCredit.id, demandeCredit.client.id, demandeCredit.client.fullName
 * inside the @Transactional service method.
 *
 * @Data @Builder is the standard response DTO pattern in this codebase.
 * All imports are java.* / java.time.* (no javax.*).
 */
@Data
@Builder
public class CreditResponse {

    private Long id;

    /** Flattened from Credit.demandeCredit (LAZY — resolved inside @Transactional). */
    private Long demandeCreditId;
    private Long clientId;
    private String clientFullName;

    /** Credit own fields. */
    private String loanType;
    private BigDecimal principalAmount;
    private BigDecimal annualRate;
    private OffsetDateTime startDate;
    private Integer totalInstallments;
    private BigDecimal totalCost;

    private OffsetDateTime createdAt;
}

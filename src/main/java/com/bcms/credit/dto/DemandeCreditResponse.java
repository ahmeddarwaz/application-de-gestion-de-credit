package com.bcms.credit.dto;

import com.bcms.entity.DemandeCredit;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Full loan request detail response (DEMANDE-04).
 *
 * Returned by:
 *  - GET /api/v1/requests/{id}       (client own detail)
 *  - POST /api/v1/requests           (client submission confirmation)
 *  - PATCH /api/v1/advisor/requests/{id}/status (advisor status change confirmation)
 *
 * All nested entity fields are flattened to scalar values so this DTO can be
 * serialized without any open Hibernate session (OSIV is OFF). The mapper
 * reads client.id, client.fullName, loanType.code, loanType.label inside
 * the @Transactional service method.
 *
 * @Data @Builder is the standard response DTO pattern in this codebase.
 * All imports are java.* / java.time.* (no javax.*).
 */
@Data
@Builder
public class DemandeCreditResponse {

    private Long id;

    /** Client who owns this request (flattened from client association). */
    private Long clientId;
    private String clientFullName;

    /** Loan type fields (flattened from loanType association). */
    private String loanTypeCode;
    private String loanTypeLabel;

    private BigDecimal amount;
    private Integer durationMonths;
    private String purpose;

    /** Current request status in the lifecycle state machine. */
    private DemandeCredit.Status status;

    private OffsetDateTime createdAt;
}

package com.bcms.credit.dto;

import com.bcms.entity.DemandeCredit;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Compact loan request summary response for list endpoints.
 *
 * Returned by:
 *  - GET /api/v1/requests               (client's own list)
 *  - GET /api/v1/advisor/requests        (advisor paginated list — DEMANDE-05)
 *
 * Omits purpose, loanTypeCode compared to DemandeCreditResponse — carries
 * only the fields needed for list views and dashboards.
 *
 * All nested entity fields are flattened to scalars — no LAZY associations
 * in the DTO, so serialization is safe after the @Transactional boundary closes.
 *
 * @Data @Builder is the standard response DTO pattern in this codebase.
 */
@Data
@Builder
public class DemandeCreditSummaryResponse {

    private Long id;

    /** Client who owns this request (flattened from client association). */
    private Long clientId;
    private String clientFullName;

    /** Loan type label (flattened from loanType association). */
    private String loanTypeLabel;

    private BigDecimal amount;

    /** Current request status. */
    private DemandeCredit.Status status;

    private OffsetDateTime createdAt;
}

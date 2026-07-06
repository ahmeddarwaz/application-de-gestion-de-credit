package com.bcms.repayment.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Full repayment schedule response (ECHEANCIER-04, ECHEANCIER-05).
 *
 * Returned by:
 *  - GET /api/v1/credits/{id}/schedule          (client own schedule)
 *  - GET /api/v1/advisor/credits/{id}/schedule  (advisor portfolio schedule)
 *
 * echeances is resolved from the LAZY Echeancier.echeances collection inside the
 * service @Transactional method (OSIV is OFF).
 *
 * @Data @Builder is the standard response DTO pattern in this codebase.
 */
@Data
@Builder
public class EcheancierResponse {

    private Long id;
    private Long creditId;
    private List<EcheanceResponse> echeances;
}

package com.bcms.credit.dto;

import com.bcms.entity.DemandeCredit;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Request DTO for advisor status change on a loan request (D-09).
 *
 * Body: { "status": "EN_ANALYSE" }
 *
 * Phase 4 valid transition: EN_ATTENTE → EN_ANALYSE only.
 * Any other transition throws IllegalStatusTransitionException → HTTP 422.
 *
 * @Data is safe on DTOs (not on JPA entities — see CLAUDE.md).
 * All imports are jakarta.* (never javax.*).
 */
@Data
public class ChangeStatusRequest {

    /** New status to apply. Only EN_ANALYSE is valid in Phase 4 (from EN_ATTENTE state). */
    @NotNull(message = "Status must not be null")
    private DemandeCredit.Status status;
}

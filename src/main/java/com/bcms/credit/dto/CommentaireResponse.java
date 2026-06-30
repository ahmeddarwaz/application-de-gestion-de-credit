package com.bcms.credit.dto;

import lombok.Builder;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * Response DTO for a created comment (D-10, DEMANDE-08).
 *
 * Returned by POST /api/v1/advisor/requests/{id}/comments.
 *
 * advisorId is flattened from chargeClientele.id — no LAZY association in the DTO,
 * safe to serialize after the @Transactional boundary closes.
 *
 * @Data @Builder is the standard response DTO pattern in this codebase.
 */
@Data
@Builder
public class CommentaireResponse {

    private Long id;
    private String text;

    /** Advisor who authored this comment (flattened from chargeClientele.id). */
    private Long advisorId;

    private OffsetDateTime createdAt;
}

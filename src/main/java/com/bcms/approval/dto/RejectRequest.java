package com.bcms.approval.dto;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Request body for the POST /{id}/reject endpoint (APPROBATION-03).
 *
 * The rejection reason is mandatory, but its presence is enforced solely at the service layer:
 * DemandeCreditService.changeStatus() throws UnprocessableEntityException (HTTP 422) when the
 * reason is null or blank, before any persistence (D-03). This DTO only bounds the reason's
 * length via @Size — an over-length reason still fails Bean Validation and returns HTTP 400
 * (TECH-01), while a missing or blank reason reaches the controller and the service guard,
 * yielding the documented 422 contract (APPROBATION-03).
 *
 * Use @Getter @Setter @NoArgsConstructor (NOT @Data / @Builder) — this is a request DTO
 * deserialized from the request body; Builder is not needed.
 * Never use @Data on JPA entities (CLAUDE.md) — same discipline applied to request DTOs for consistency.
 *
 * All imports are jakarta.* (never javax.*).
 */
@Getter
@Setter
@NoArgsConstructor
public class RejectRequest {

    /**
     * Mandatory rejection reason provided by the advisor.
     * Presence (non-null, non-blank) is enforced at the service layer, not here.
     * Bounded to 2000 characters to match the VARCHAR(2000) rejection_reason column (V5 migration).
     */
    @Size(max = 2000)
    private String reason;
}

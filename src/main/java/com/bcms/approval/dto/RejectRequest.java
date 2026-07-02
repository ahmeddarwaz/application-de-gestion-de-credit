package com.bcms.approval.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Request body for the POST /{id}/reject endpoint (APPROBATION-03).
 *
 * The rejection reason is mandatory — a blank or absent reason returns HTTP 400 (Bean Validation)
 * and is additionally guarded at the service layer with a 422 check (defense in depth, T-05-05).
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
     * Bounded to 2000 characters to match the VARCHAR(2000) rejection_reason column (V5 migration).
     */
    @NotBlank(message = "Rejection reason is mandatory")
    @Size(max = 2000)
    private String reason;
}

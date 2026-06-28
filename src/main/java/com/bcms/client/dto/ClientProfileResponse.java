package com.bcms.client.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Full client profile response shape (D-07).
 *
 * Returned by:
 *  GET  /api/v1/clients/me          — client self-profile
 *  GET  /api/v1/advisor/clients/{id} — advisor viewing an assigned client
 *  PATCH /api/v1/clients/me/personal — after personal update (D-09)
 *  PATCH /api/v1/clients/me/financial — after financial update (D-09)
 *
 * advisorId and advisorEmail are null when the client is unassigned
 * (charge_clientele_id IS NULL). ChargeClientele has no fullName field —
 * advisor display value is email (RESEARCH Q3 open question resolution).
 *
 * @Data is safe — this is a POJO, not a JPA entity (CLAUDE.md).
 * @Builder requires @NoArgsConstructor + @AllArgsConstructor together.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClientProfileResponse {

    private Long id;
    private String email;
    private String fullName;
    private String cin;

    /** TIMESTAMP WITH TIME ZONE — OffsetDateTime per Phase 1 decision. */
    private OffsetDateTime dateOfBirth;

    private String address;
    private String phone;

    /** NUMERIC(15,2) financial field — BigDecimal mandatory (TECH-03). */
    private BigDecimal monthlyIncome;

    private String employer;
    private String employmentType;

    /** Null if client is unassigned (D-11). */
    private Long advisorId;

    /**
     * Advisor email used as display identifier since ChargeClientele has no fullName.
     * Null if client is unassigned.
     */
    private String advisorEmail;
}

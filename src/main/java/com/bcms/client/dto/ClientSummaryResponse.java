package com.bcms.client.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Compact client summary response for paginated advisor and admin lists.
 *
 * Returned by:
 *  GET /api/v1/advisor/clients            — list of assigned clients (D-05)
 *  PUT /api/v1/admin/clients/{id}/assign  — after assignment (D-10)
 *
 * assignedAdvisorId is null if the client is unassigned (D-11).
 *
 * @Data is safe — POJO, not JPA entity (CLAUDE.md).
 * @Builder requires @NoArgsConstructor + @AllArgsConstructor.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClientSummaryResponse {

    private Long clientId;
    private String fullName;
    private String email;
    private String cin;

    /** Null if client is unassigned (D-11). */
    private Long assignedAdvisorId;
}

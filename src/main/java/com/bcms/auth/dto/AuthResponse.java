package com.bcms.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * JWT authentication response shape (D-07).
 *
 * Returned by POST /api/v1/auth/login and /register.
 * Shape: { token, type: "Bearer", expiresIn: 1800, role }
 *
 * @Builder + @NoArgsConstructor + @AllArgsConstructor are all required together
 * when using @Builder on a class with @Data (Lombok's Builder requires all-args constructor).
 * @Data is safe — this is a POJO, not a JPA entity (CLAUDE.md).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {

    /** The signed HS256 JWT token string. Never log this value (T-02-13). */
    private String token;

    /** Always "Bearer" (D-07). */
    private String type;

    /** Token lifetime in seconds — always 1800 (30 min) (D-07, T-02-01). */
    private long expiresIn;

    /** "ROLE_CLIENT" or "ROLE_CHARGE" (D-07, AUTH-02). */
    private String role;
}

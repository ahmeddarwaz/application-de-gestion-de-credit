package com.bcms.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * Request body for POST /api/v1/auth/login.
 *
 * @Data is safe here — LoginRequest is a POJO, not a JPA entity (CLAUDE.md).
 * jakarta.validation.constraints are used (never javax.*).
 */
@Data
public class LoginRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Email must be valid")
    private String email;

    @NotBlank(message = "Password is required")
    private String password;
}

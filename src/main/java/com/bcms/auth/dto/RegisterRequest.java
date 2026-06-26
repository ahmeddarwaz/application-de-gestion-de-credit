package com.bcms.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Request body for POST /api/v1/auth/register (D-13).
 *
 * Fields: email, password (min 8 chars), nom, prenom.
 * Creates a Client account with ROLE_CLIENT.
 * @Data is safe — this is a POJO, not a JPA entity (CLAUDE.md).
 * All imports are jakarta.* (never javax.*).
 */
@Data
public class RegisterRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Email must be valid")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, message = "Password must be at least 8 characters")
    private String password;

    @NotBlank(message = "Nom is required")
    private String nom;

    @NotBlank(message = "Prenom is required")
    private String prenom;
}

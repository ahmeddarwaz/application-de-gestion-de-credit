package com.bcms.admin.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Request DTO for POST /api/v1/admin/advisors (D-12).
 *
 * All four fields are required (not-blank validated); GlobalExceptionHandler maps
 * MethodArgumentNotValidException to 400 with field-level violations map.
 *
 * Security invariants:
 *  T-03-08: NO role field — the caller cannot request a specific role.
 *           AdminService hard-codes ROLE_CHARGE for all created advisors.
 *  T-03-10: @Size(min=8) enforces minimum password length before BCrypt encoding.
 *
 * @Data is safe — POJO, not a JPA entity (CLAUDE.md).
 * All imports are jakarta.* (never javax.*).
 */
@Data
public class CreateAdvisorRequest {

    /** Advisor's login email — must be unique across utilisateur table. */
    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid email address")
    private String email;

    /** Plain-text password — BCrypt-encoded by AdminService before persistence (AUTH-04). */
    @NotBlank(message = "Password is required")
    @Size(min = 8, message = "Password must be at least 8 characters")
    private String password;

    /** Advisor's internal staff identifier. */
    @NotBlank(message = "Matricule is required")
    @Size(max = 100, message = "Matricule must not exceed 100 characters")
    private String matricule;

    /** Advisor's department (e.g., Loans, Credit). */
    @NotBlank(message = "Department is required")
    @Size(max = 100, message = "Department must not exceed 100 characters")
    private String department;
}

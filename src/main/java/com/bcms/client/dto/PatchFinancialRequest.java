package com.bcms.client.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * PATCH request DTO for updating a client's financial profile fields (USER-02).
 *
 * All fields are NULLABLE — this is a partial-update (PATCH) operation.
 * Only non-null fields will be applied to the entity via MapStruct
 * NullValuePropertyMappingStrategy.IGNORE.
 *
 * All constraint annotations are optional-field-safe — partial updates must be permitted.
 *
 * @DecimalMin activates only when monthlyIncome is non-null (Bean Validation
 * skips null fields for @DecimalMin, per RESEARCH Q8).
 *
 * @Data only (no @Builder) — request DTOs do not need builder pattern.
 * All imports are jakarta.* (never javax.*).
 */
@Data
public class PatchFinancialRequest {

    @DecimalMin(value = "0.00", message = "Monthly income must be non-negative")
    private BigDecimal monthlyIncome;

    @Size(max = 255, message = "Employer must not exceed 255 characters")
    private String employer;

    @Size(max = 100, message = "Employment type must not exceed 100 characters")
    private String employmentType;
}

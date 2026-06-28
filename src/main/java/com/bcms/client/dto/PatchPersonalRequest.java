package com.bcms.client.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * PATCH request DTO for updating a client's personal profile fields (USER-01).
 *
 * All fields are NULLABLE — this is a partial-update (PATCH) operation.
 * Only non-null fields will be applied to the entity via MapStruct
 * NullValuePropertyMappingStrategy.IGNORE.
 *
 * All constraint annotations are optional-field-safe: no required-field
 * validators are used so clients can send just one field at a time.
 *
 * @Data only (no @Builder) — request DTOs do not need builder pattern.
 * @Size activates only when the field is non-null (Bean Validation skips
 * null fields for @Size constraints, per RESEARCH Q8).
 * All imports are jakarta.* (never javax.*).
 */
@Data
public class PatchPersonalRequest {

    @Size(max = 255, message = "Full name must not exceed 255 characters")
    private String fullName;

    @Size(max = 50, message = "CIN must not exceed 50 characters")
    private String cin;

    @Size(max = 500, message = "Address must not exceed 500 characters")
    private String address;

    @Size(max = 50, message = "Phone must not exceed 50 characters")
    private String phone;

    /** OffsetDateTime — no @Size; type validates date semantics. */
    private OffsetDateTime dateOfBirth;
}

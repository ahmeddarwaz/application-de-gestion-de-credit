package com.bcms.credit.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Request DTO for advisor comment on a loan request (D-10).
 *
 * Body: { "text": "..." }
 *
 * text is @NotBlank — a comment must contain meaningful text, not just whitespace.
 * Max 2000 chars matches commentaire.text column capacity (DEMANDE-08).
 *
 * @Data is safe on DTOs (not on JPA entities — see CLAUDE.md).
 * All imports are jakarta.* (never javax.*).
 */
@Data
public class AddCommentRequest {

    /** Comment text body. Must not be blank; max 2000 characters. */
    @NotBlank(message = "Comment text must not be blank")
    @Size(max = 2000, message = "Comment text must not exceed 2000 characters")
    private String text;
}

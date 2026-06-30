package com.bcms.document.dto;

import lombok.Builder;
import lombok.Data;

import java.time.OffsetDateTime;

/**
 * Response DTO returned by the document upload endpoint (DOC-01, D-13).
 *
 * Contains document metadata only — no binary data in the response body.
 * The client can use documentId to construct a download URL if needed.
 *
 * OffsetDateTime is used for uploadedAt to match the BaseEntity.createdAt column
 * type (TIMESTAMP WITH TIME ZONE mapped as OffsetDateTime — Phase 01 P03 decision).
 *
 * @Data is safe on DTOs (not entities) — see CLAUDE.md.
 * @Builder allows fluent construction in DocumentService without a setter-heavy approach.
 */
@Data
@Builder
public class DocumentMetadataResponse {

    /** The persisted document ID — can be used by advisor to download. */
    private Long documentId;

    /** Original filename as supplied by the client (sanitised — no path traversal). */
    private String originalFilename;

    /** MIME type as reported by the client and validated against the allowed set. */
    private String mimeType;

    /** File size in bytes (validated to be <= 10 MB). */
    private Long fileSize;

    /** Timestamp when the document was persisted (from BaseEntity.createdAt). */
    private OffsetDateTime uploadedAt;
}

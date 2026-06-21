package com.bcms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Stores the binary content of uploaded documents using PostgreSQL's inline BYTEA type.
 * Separated from Document metadata to avoid loading binary data on every document query.
 * Maps to the document_content table.
 *
 * document_content.document_id is the FK column in the V1 schema, so this is
 * the owning side of the OneToOne relationship with Document.
 *
 * CRITICAL: byte[] WITHOUT @Lob — @Lob on byte[] maps to PostgreSQL oid (LargeObject),
 * requiring explicit transaction management for reads and writes (see CLAUDE.md).
 * Using @Column(columnDefinition = "bytea") forces the correct inline binary type.
 * NO @Data — see CLAUDE.md.
 */
@Entity
@Table(name = "document_content")
@Getter
@Setter
@NoArgsConstructor
public class DocumentContent extends BaseEntity {

    /**
     * Owning side FK — document_content.document_id BIGINT NOT NULL UNIQUE REFERENCES document(id).
     * UNIQUE constraint in V1 migration enforces the 1:1 at DB level.
     */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false)
    private Document document;

    /**
     * Binary file data stored as PostgreSQL BYTEA — inline storage, no OID, no @Lob.
     */
    @Column(name = "data", columnDefinition = "bytea")
    private byte[] data;
}

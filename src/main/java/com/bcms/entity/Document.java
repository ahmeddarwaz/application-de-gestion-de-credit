package com.bcms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Document metadata entity — stores filename, MIME type, and size.
 * Binary content is stored in the separate DocumentContent entity to allow
 * metadata-only queries without loading potentially large byte arrays.
 * Maps to the document table.
 *
 * Inverse side of the OneToOne with DocumentContent (FK is on document_content.document_id).
 * NO @Data — see CLAUDE.md.
 */
@Entity
@Table(name = "document")
@Getter
@Setter
@NoArgsConstructor
public class Document extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "demande_credit_id", nullable = false)
    private DemandeCredit demandeCredit;

    @Column(name = "original_filename")
    private String originalFilename;

    @Column(name = "mime_type")
    private String mimeType;

    @Column(name = "file_size")
    private Long fileSize;

    /**
     * Inverse side of the 1:1 relationship — DocumentContent holds the FK (document_id).
     * The UNIQUE constraint on document_content.document_id (V1 migration) enforces 1:1 at DB level.
     */
    @OneToOne(mappedBy = "document", fetch = FetchType.LAZY)
    private DocumentContent content;
}

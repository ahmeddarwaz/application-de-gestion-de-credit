package com.bcms.document;

import com.bcms.entity.DocumentContent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for DocumentContent entities (binary BYTEA storage).
 *
 * Provides a derived-query to fetch binary content by the associated document's ID —
 * used exclusively by DocumentService.download() to stream the file bytes to the client
 * with the correct Content-Type and Content-Disposition headers (DOC-05).
 *
 * DocumentContent.document_id is the FK column (owning side of the 1:1 relationship).
 * The UNIQUE constraint on document_content.document_id enforces 1:1 at DB level (V1 migration).
 *
 * All imports are jakarta.* / Spring namespaces (never javax.*).
 */
@Repository
public interface DocumentContentRepository extends JpaRepository<DocumentContent, Long> {

    /**
     * Fetch the binary content for a given document (DOC-05).
     *
     * Returns Optional.empty() if no content row exists for the document ID,
     * which DocumentService treats as ResourceNotFoundException → 404.
     *
     * @param documentId the ID of the Document metadata entity
     * @return Optional containing DocumentContent if present, empty otherwise
     */
    Optional<DocumentContent> findByDocumentId(Long documentId);
}

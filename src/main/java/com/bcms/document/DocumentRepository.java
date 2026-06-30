package com.bcms.document;

import com.bcms.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA repository for Document metadata entities.
 *
 * Provides a derived-query method for listing all documents associated with a
 * given loan request (demandeCredit) — used by the advisor document list endpoint (DOC-04).
 *
 * DocumentContent (binary) is stored separately and accessed via DocumentContentRepository.
 * This repository never loads binary data, enabling metadata-only queries without
 * materialising potentially large byte arrays.
 *
 * All imports are jakarta.* / Spring namespaces (never javax.*).
 */
@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {

    /**
     * Retrieve all documents attached to a given loan request (DOC-04).
     *
     * Used by DocumentService.listByRequest() to build the advisor's document list.
     * The join is: document.demande_credit_id = :demandeCreditId.
     *
     * @param demandeCreditId the ID of the loan request
     * @return list of Document metadata entities for that request (empty if none)
     */
    List<Document> findByDemandeCreditId(Long demandeCreditId);
}

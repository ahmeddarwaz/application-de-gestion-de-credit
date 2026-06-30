package com.bcms.document;

import com.bcms.credit.DemandeCreditRepository;
import com.bcms.document.dto.DocumentMetadataResponse;
import com.bcms.entity.DemandeCredit;
import com.bcms.entity.Document;
import com.bcms.entity.DocumentContent;
import com.bcms.exception.DocumentValidationException;
import com.bcms.exception.ResourceNotFoundException;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * Service for document upload, listing, and download.
 *
 * Implements the two-entity atomic save pattern:
 *   1. documentRepository.save(document) — generates PK via bcms_seq
 *   2. content.setDocument(savedDocument) — FK reference now valid
 *   3. documentContentRepository.save(content) — FK constraint satisfied
 * Reversed order violates the document_content.document_id FK (V1 migration).
 *
 * File validation (D-11, D-12):
 *   - Size checked FIRST (service-layer guard) — MaxUploadSizeExceededException from
 *     the servlet layer is also mapped to 400 via GlobalExceptionHandler (T-04-03).
 *   - Dual MIME type and extension check: both must pass to prevent spoofing (T-04-08).
 *   - Null filename guard before extension parsing (T-04-12).
 *
 * Advisor scope enforcement (T-04-10):
 *   download() and listByRequest() verify that the document's demandeCredit.client
 *   is assigned to the requesting advisor — returns 404 (not 403) on mismatch.
 *
 * BYTEA, NOT @Lob — DocumentContent.data is byte[] with @Column(columnDefinition="bytea").
 *
 * Constructor injection, all jakarta.* imports, @Transactional on all write/read methods.
 */
@Service
public class DocumentService {

    // ─── Validation constants (D-11, D-12) ───────────────────────────────────

    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "application/pdf",
            "image/jpeg",
            "image/png"
    );

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            ".pdf",
            ".jpg",
            ".jpeg",
            ".png"
    );

    /** 10 MB in bytes — service-layer guard (D-12). */
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;

    // ─── Dependencies ─────────────────────────────────────────────────────────

    private final DocumentRepository documentRepository;
    private final DocumentContentRepository documentContentRepository;
    private final DemandeCreditRepository demandeCreditRepository;

    public DocumentService(DocumentRepository documentRepository,
                           DocumentContentRepository documentContentRepository,
                           DemandeCreditRepository demandeCreditRepository) {
        this.documentRepository = documentRepository;
        this.documentContentRepository = documentContentRepository;
        this.demandeCreditRepository = demandeCreditRepository;
    }

    // ─── Private validation ────────────────────────────────────────────────────

    /**
     * Validate file size, MIME type, filename presence, and extension (D-11, D-12).
     *
     * Size is checked first to fail fast before reading the filename or content type.
     * MIME and extension are dual-checked: both must be in their respective allowed sets
     * to prevent Content-Type spoofing (T-04-08).
     *
     * @param file the uploaded multipart file
     * @throws DocumentValidationException if any constraint is violated
     */
    private void validateFile(MultipartFile file) {
        // 1. Size check first (service-layer guard — servlet layer also enforced at 10MB)
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new DocumentValidationException(
                    "File size exceeds the maximum allowed limit: "
                            + file.getSize() + " bytes (max 10 MB)");
        }

        // 2. MIME type check (T-04-08: dual MIME + extension guard)
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType)) {
            throw new DocumentValidationException(
                    "Unsupported MIME type: " + contentType
                            + ". Allowed: application/pdf, image/jpeg, image/png");
        }

        // 3. Null filename guard (T-04-12: prevent NPE before extension parsing)
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new DocumentValidationException(
                    "Missing filename: the uploaded file must have a non-empty filename");
        }

        // 4. Extension check (T-04-08: dual guard — MIME alone can be spoofed)
        int dotIndex = originalFilename.lastIndexOf('.');
        String extension = dotIndex >= 0
                ? originalFilename.substring(dotIndex).toLowerCase()
                : "";
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new DocumentValidationException(
                    "Unsupported file extension: '" + extension
                            + "'. Allowed: .pdf, .jpg, .jpeg, .png");
        }
    }

    // ─── Public API ───────────────────────────────────────────────────────────

    /**
     * Upload a document for a client's loan request (DOC-01, DOC-02, D-13).
     *
     * Validates the file, verifies client ownership of the loan request (T-04-11),
     * then atomically saves Document metadata first and DocumentContent bytes second
     * (critical FK save order — PATTERNS.md).
     *
     * @param clientId  the authenticated client's ID (from @AuthenticationPrincipal)
     * @param requestId the target loan request ID (untrusted path variable)
     * @param file      the uploaded multipart file
     * @return DocumentMetadataResponse with the persisted document ID and metadata
     * @throws DocumentValidationException  if the file fails MIME/extension/size/filename validation
     * @throws ResourceNotFoundException    if the loan request does not exist or is not owned by clientId
     */
    @Transactional
    public DocumentMetadataResponse upload(Long clientId, Long requestId, MultipartFile file) {
        // Step 1: Validate file (throws DocumentValidationException on violation)
        validateFile(file);

        // Step 2: Ownership check — 404 if request does not belong to this client (T-04-11)
        DemandeCredit demandeCredit = demandeCreditRepository
                .findByIdAndClientId(requestId, clientId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Loan request not found: " + requestId));

        // Step 3: Build and save Document metadata FIRST (generates PK)
        Document document = new Document();
        document.setDemandeCredit(demandeCredit);
        document.setOriginalFilename(file.getOriginalFilename());
        document.setMimeType(file.getContentType());
        document.setFileSize(file.getSize());
        Document savedDocument = documentRepository.save(document);

        // Step 4: Build DocumentContent with FK set to the persisted Document (not the transient one)
        DocumentContent content = new DocumentContent();
        content.setDocument(savedDocument);
        try {
            content.setData(file.getBytes());
        } catch (IOException e) {
            throw new DocumentValidationException(
                    "Failed to read uploaded file bytes: " + e.getMessage(), e);
        }
        documentContentRepository.save(content);

        // Step 5: Return metadata response (no binary data in body — D-13)
        return DocumentMetadataResponse.builder()
                .documentId(savedDocument.getId())
                .originalFilename(savedDocument.getOriginalFilename())
                .mimeType(savedDocument.getMimeType())
                .fileSize(savedDocument.getFileSize())
                .uploadedAt(savedDocument.getCreatedAt())
                .build();
    }

    /**
     * List all document metadata for a loan request (DOC-04).
     *
     * Enforces advisor scope: verifies that the loan request's assigned client
     * belongs to the requesting advisor — returns 404 on mismatch (T-04-10, 404-not-403).
     *
     * Returns an empty list (not 404) if the request exists and belongs to the advisor's
     * client portfolio but has no uploaded documents yet.
     *
     * @param advisorId the authenticated advisor's ID
     * @param requestId the target loan request ID
     * @return list of DocumentMetadataResponse (may be empty)
     * @throws ResourceNotFoundException if the loan request is not found or does not belong to advisorId's clients
     */
    @Transactional(readOnly = true)
    public List<DocumentMetadataResponse> listByRequest(Long advisorId, Long requestId) {
        // Load the loan request and verify advisor scope via the join path
        DemandeCredit demandeCredit = demandeCreditRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Loan request not found: " + requestId));

        // Advisor scope: demandeCredit → client → chargeClientele.id must match (T-04-10)
        if (!demandeCredit.getClient().getChargeClientele().getId().equals(advisorId)) {
            throw new ResourceNotFoundException("Loan request not found: " + requestId);
        }

        // Fetch and map documents for this request
        return documentRepository.findByDemandeCreditId(requestId)
                .stream()
                .map(doc -> DocumentMetadataResponse.builder()
                        .documentId(doc.getId())
                        .originalFilename(doc.getOriginalFilename())
                        .mimeType(doc.getMimeType())
                        .fileSize(doc.getFileSize())
                        .uploadedAt(doc.getCreatedAt())
                        .build())
                .toList();
    }

    /**
     * Download a document's binary content (DOC-05).
     *
     * Enforces advisor scope: the document's demandeCredit.client.chargeClientele.id
     * must match advisorId — returns 404 on mismatch (T-04-10, 404-not-403).
     *
     * Sets Content-Type from the stored MIME type and Content-Disposition: attachment
     * with the original filename so the browser triggers a file download.
     *
     * Return type ResponseEntity<byte[]> is the Spring-recommended approach for binary
     * streaming without a streaming output (PATTERNS.md File Download Pattern).
     * No @Lob is used anywhere — DocumentContent.data is @Column(columnDefinition="bytea").
     *
     * @param advisorId  the authenticated advisor's ID
     * @param documentId the target document ID
     * @return ResponseEntity<byte[]> with Content-Type and Content-Disposition headers set
     * @throws ResourceNotFoundException if the document or its content is not found,
     *                                   or if the advisor does not own the document's client
     */
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> download(Long advisorId, Long documentId) {
        // Load document metadata
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Document not found: " + documentId));

        // Advisor scope check (T-04-10): document → demandeCredit → client → chargeClientele.id
        if (!document.getDemandeCredit().getClient().getChargeClientele().getId().equals(advisorId)) {
            throw new ResourceNotFoundException("Document not found: " + documentId);
        }

        // Load binary content
        DocumentContent content = documentContentRepository.findByDocumentId(documentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Document content not found: " + documentId));

        // Build response headers with Content-Type and Content-Disposition: attachment
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(document.getMimeType()));
        headers.setContentDisposition(
                ContentDisposition.attachment()
                        .filename(document.getOriginalFilename())
                        .build());

        return new ResponseEntity<>(content.getData(), headers, HttpStatus.OK);
    }
}

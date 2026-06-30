package com.bcms.document;

import com.bcms.document.dto.DocumentMetadataResponse;
import com.bcms.entity.ChargeClientele;
import com.bcms.entity.Client;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * REST controller for document upload (client) and listing/download (advisor).
 *
 * Base path: /api/v1
 *
 * CLIENT endpoints (ROLE_CLIENT — DOC-01, DOC-02):
 *  POST /api/v1/requests/{requestId}/documents — upload a document for a loan request (201 Created)
 *
 * ADVISOR endpoints (ROLE_CHARGE — DOC-04, DOC-05):
 *  GET /api/v1/advisor/requests/{requestId}/documents — list document metadata for a request
 *  GET /api/v1/advisor/documents/{documentId}         — download document binary with correct headers
 *
 * Role guards:
 *  @PreAuthorize("hasRole('CLIENT')") — upload path (D-13)
 *  @PreAuthorize("hasRole('CHARGE')") — advisor list and download paths (DOC-04, DOC-05)
 *
 * Authentication principal:
 *  @AuthenticationPrincipal Client client           — safe because ROLE_CLIENT guard fires first
 *  @AuthenticationPrincipal ChargeClientele advisor — safe because ROLE_CHARGE guard fires first
 *
 * No try/catch — all exceptions propagate to GlobalExceptionHandler:
 *  DocumentValidationException → 400 (MIME/extension/size/filename violations)
 *  MaxUploadSizeExceededException → 400 (servlet-layer 10MB guard)
 *  ResourceNotFoundException → 404 (request not owned / document not found / scope mismatch)
 *  AccessDeniedException (@PreAuthorize failure) → 403
 *
 * Constructor injection — no @Autowired field injection (CLAUDE.md).
 * All imports are jakarta.* / Spring namespaces (never javax.*).
 */
@RestController
@RequestMapping("/api/v1")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    // ─── CLIENT ENDPOINTS ─────────────────────────────────────────────────────

    /**
     * Upload a PDF, JPG, or PNG document for a specific loan request (DOC-01, DOC-02, D-13).
     *
     * Returns HTTP 201 Created with DocumentMetadataResponse — no binary in the response body.
     * The upload is rejected with 400 if:
     *  - MIME type is not application/pdf, image/jpeg, or image/png (T-04-08)
     *  - File extension is not .pdf, .jpg, .jpeg, or .png (T-04-08)
     *  - File size exceeds 10 MB at the service layer (T-04-09)
     *  - Filename is null or blank (T-04-12)
     * The upload is rejected with 404 if:
     *  - The loan request does not exist or is not owned by the authenticated client (T-04-11)
     *
     * @param client    the authenticated client (from JWT; safe because ROLE_CLIENT guard)
     * @param requestId the target loan request ID (untrusted path variable)
     * @param file      the multipart file upload (multipart/form-data field "file")
     * @return 201 Created with DocumentMetadataResponse
     */
    @PostMapping("/requests/{requestId}/documents")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<DocumentMetadataResponse> uploadDocument(
            @AuthenticationPrincipal Client client,
            @PathVariable Long requestId,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(documentService.upload(client.getId(), requestId, file));
    }

    // ─── ADVISOR ENDPOINTS ────────────────────────────────────────────────────

    /**
     * List metadata for all documents attached to a loan request (DOC-04).
     *
     * Enforces advisor scope: the loan request's client must be assigned to the
     * authenticated advisor — returns 404 on mismatch (T-04-10, 404-not-403).
     *
     * @param advisor   the authenticated advisor (from JWT; safe because ROLE_CHARGE guard)
     * @param requestId the target loan request ID
     * @return 200 OK with list of DocumentMetadataResponse (may be empty)
     */
    @GetMapping("/advisor/requests/{requestId}/documents")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<List<DocumentMetadataResponse>> listDocuments(
            @AuthenticationPrincipal ChargeClientele advisor,
            @PathVariable Long requestId) {
        return ResponseEntity.ok(documentService.listByRequest(advisor.getId(), requestId));
    }

    /**
     * Download the binary content of a document (DOC-05).
     *
     * Returns the file bytes with Content-Type matching the stored MIME type and
     * Content-Disposition: attachment so the browser triggers a file download.
     *
     * Enforces advisor scope: the document's client must be assigned to the advisor
     * — returns 404 on mismatch (T-04-10, 404-not-403).
     *
     * The service method returns ResponseEntity<byte[]> directly — no additional wrapping.
     *
     * @param advisor    the authenticated advisor (from JWT; safe because ROLE_CHARGE guard)
     * @param documentId the target document ID
     * @return ResponseEntity<byte[]> with Content-Type and Content-Disposition headers
     */
    @GetMapping("/advisor/documents/{documentId}")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<byte[]> downloadDocument(
            @AuthenticationPrincipal ChargeClientele advisor,
            @PathVariable Long documentId) {
        return documentService.download(advisor.getId(), documentId);
    }
}

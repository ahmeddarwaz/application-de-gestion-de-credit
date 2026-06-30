package com.bcms.document;

import com.bcms.credit.DemandeCreditRepository;
import com.bcms.document.dto.DocumentMetadataResponse;
import com.bcms.entity.DemandeCredit;
import com.bcms.entity.Document;
import com.bcms.entity.DocumentContent;
import com.bcms.exception.DocumentValidationException;
import com.bcms.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for DocumentService — DOC-01 through DOC-05.
 *
 * No Spring context — pure Mockito unit test.
 * Uses Mockito mock MultipartFile for upload simulation.
 *
 * Threat coverage:
 *  T-04-08: MIME type validation (dual MIME + extension check)
 *  T-04-09: File size validation (service-layer guard)
 *  T-04-11: Client ownership check via findByIdAndClientId → 404 if not owner
 *  T-04-12: Null filename guard → DocumentValidationException before extension parse
 *
 * Save-order test uses Mockito InOrder to assert documentRepository.save() before
 * documentContentRepository.save() — enforces FK integrity (PATTERNS.md critical save order).
 */
@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private DocumentContentRepository documentContentRepository;

    @Mock
    private DemandeCreditRepository demandeCreditRepository;

    @InjectMocks
    private DocumentService documentService;

    // ────────────────────────────────────────────────────────────────────────
    // Test 1: upload with disallowed MIME type throws DocumentValidationException (T-04-08)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void upload_disallowedMimeType_throwsDocumentValidationException() {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getSize()).thenReturn(1024L);
        when(file.getContentType()).thenReturn("text/plain");
        // no stub for getOriginalFilename — exception is thrown at MIME check before filename is read

        assertThatThrownBy(() -> documentService.upload(1L, 10L, file))
                .isInstanceOf(DocumentValidationException.class)
                .hasMessageContaining("MIME type");
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 2: upload with disallowed extension throws DocumentValidationException (T-04-08)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void upload_disallowedExtension_throwsDocumentValidationException() {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getContentType()).thenReturn("application/pdf");
        when(file.getOriginalFilename()).thenReturn("malware.exe");
        when(file.getSize()).thenReturn(1024L);

        assertThatThrownBy(() -> documentService.upload(1L, 10L, file))
                .isInstanceOf(DocumentValidationException.class)
                .hasMessageContaining("extension");
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 3: upload with size > 10 MB throws DocumentValidationException (T-04-09)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void upload_oversizedFile_throwsDocumentValidationException() {
        MultipartFile file = mock(MultipartFile.class);
        long oversizedBytes = 11L * 1024 * 1024; // 11 MB
        when(file.getSize()).thenReturn(oversizedBytes);

        assertThatThrownBy(() -> documentService.upload(1L, 10L, file))
                .isInstanceOf(DocumentValidationException.class)
                .hasMessageContaining("size");
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 4: upload with null original filename throws DocumentValidationException (T-04-12)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void upload_nullFilename_throwsDocumentValidationException() {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getSize()).thenReturn(1024L);
        when(file.getContentType()).thenReturn("application/pdf");
        when(file.getOriginalFilename()).thenReturn(null); // null filename

        assertThatThrownBy(() -> documentService.upload(1L, 10L, file))
                .isInstanceOf(DocumentValidationException.class)
                .hasMessageContaining("filename");
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 5: upload to request not owned by client throws ResourceNotFoundException (T-04-11)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void upload_notOwnedRequest_throwsResourceNotFoundException() {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getSize()).thenReturn(1024L);
        when(file.getContentType()).thenReturn("application/pdf");
        when(file.getOriginalFilename()).thenReturn("doc.pdf");
        when(demandeCreditRepository.findByIdAndClientId(10L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> documentService.upload(1L, 10L, file))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("10");
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 6: valid upload saves Document FIRST then DocumentContent (critical save order)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void upload_validFile_savesDocumentBeforeContent_returnsMetadata() throws IOException {
        // Arrange
        Long clientId = 1L;
        Long requestId = 10L;

        MultipartFile file = mock(MultipartFile.class);
        when(file.getSize()).thenReturn(5120L);
        when(file.getContentType()).thenReturn("application/pdf");
        when(file.getOriginalFilename()).thenReturn("contract.pdf");
        when(file.getBytes()).thenReturn(new byte[]{1, 2, 3});

        DemandeCredit demandeCredit = new DemandeCredit();

        when(demandeCreditRepository.findByIdAndClientId(requestId, clientId))
                .thenReturn(Optional.of(demandeCredit));

        // Simulate documentRepository.save returning a Document with ID and createdAt
        Document savedDocument = new Document();
        savedDocument.setId(42L);
        savedDocument.setOriginalFilename("contract.pdf");
        savedDocument.setMimeType("application/pdf");
        savedDocument.setFileSize(5120L);
        savedDocument.setDemandeCredit(demandeCredit);

        // Override the default createdAt with a test value
        // BaseEntity.createdAt is set by @CreationTimestamp — we simulate it here
        when(documentRepository.save(any(Document.class))).thenReturn(savedDocument);

        DocumentContent savedContent = new DocumentContent();
        when(documentContentRepository.save(any(DocumentContent.class))).thenReturn(savedContent);

        // Act
        DocumentMetadataResponse response = documentService.upload(clientId, requestId, file);

        // Assert: verify save order (documentRepository BEFORE documentContentRepository)
        InOrder order = inOrder(documentRepository, documentContentRepository);
        order.verify(documentRepository).save(any(Document.class));
        order.verify(documentContentRepository).save(any(DocumentContent.class));

        // Assert response fields
        assertThat(response).isNotNull();
        assertThat(response.getDocumentId()).isEqualTo(42L);
        assertThat(response.getOriginalFilename()).isEqualTo("contract.pdf");
        assertThat(response.getMimeType()).isEqualTo("application/pdf");
        assertThat(response.getFileSize()).isEqualTo(5120L);
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 7: download by advisor not owning the document throws ResourceNotFoundException (T-04-10)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void download_notOwnedDocument_throwsResourceNotFoundException() {
        Long advisorId = 99L; // a different advisor
        Long documentId = 1L;

        // Build a document owned by a DIFFERENT advisor's client
        com.bcms.entity.ChargeClientele otherAdvisor = new com.bcms.entity.ChargeClientele();
        otherAdvisor.setId(77L);

        com.bcms.entity.Client client = new com.bcms.entity.Client();
        client.setChargeClientele(otherAdvisor);

        DemandeCredit demandeCredit = new DemandeCredit();
        demandeCredit.setClient(client);

        Document document = new Document();
        document.setId(documentId);
        document.setDemandeCredit(demandeCredit);

        when(documentRepository.findById(documentId)).thenReturn(Optional.of(document));

        // Act + Assert: advisorId=99 vs chargeClientele.id=77 → 404-not-403 (T-04-10)
        assertThatThrownBy(() -> documentService.download(advisorId, documentId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(String.valueOf(documentId));
    }
}

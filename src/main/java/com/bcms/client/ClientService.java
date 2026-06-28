package com.bcms.client;

import com.bcms.client.dto.ClientProfileResponse;
import com.bcms.client.dto.PatchFinancialRequest;
import com.bcms.client.dto.PatchPersonalRequest;
import com.bcms.client.mapper.ClientMapper;
import com.bcms.entity.Client;
import com.bcms.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service for client self-service profile management (USER-01, USER-02).
 *
 * Security invariants:
 *  T-03-01: clientId is always taken from @AuthenticationPrincipal Client.getId()
 *           in ClientController — clients can never access another client's profile.
 *  T-03-02: Only DTO fields (fullName, cin, address, phone, dateOfBirth,
 *           monthlyIncome, employer, employmentType) can be patched — role, password,
 *           id, chargeClientele are NOT in the request DTOs.
 *
 * Transaction rules:
 *  @Transactional at class level covers all mutating methods.
 *  Read-only methods override with @Transactional(readOnly = true) for performance.
 *  OSIV is OFF (spring.jpa.open-in-view=false) — all lazy association access
 *  (client.chargeClientele for advisorId/advisorEmail) MUST happen inside these
 *  @Transactional methods. The mapper is called here, so it is safe.
 *
 * No explicit save() calls in update methods:
 *  The Client entity retrieved by findById() is a managed JPA entity.
 *  MapStruct mutates its fields in-place within the active transaction.
 *  Hibernate's dirty-checking mechanism detects the changes and issues
 *  an UPDATE at transaction commit. save() would be redundant (RESEARCH Q3).
 *
 * Constructor injection only (no @Autowired field injection — PATTERNS.md).
 * All imports are jakarta.* / Spring namespaces (never javax.*).
 */
@Service
@Transactional
public class ClientService {

    private final ClientRepository clientRepository;
    private final ClientMapper clientMapper;

    public ClientService(ClientRepository clientRepository, ClientMapper clientMapper) {
        this.clientRepository = clientRepository;
        this.clientMapper = clientMapper;
    }

    /**
     * Return the full profile of the authenticated client (USER-01, D-07).
     *
     * @param clientId the authenticated client's ID (from @AuthenticationPrincipal)
     * @return ClientProfileResponse with all personal, financial, and advisor fields
     * @throws ResourceNotFoundException if no Client row exists for the given ID (→ 404)
     */
    @Transactional(readOnly = true)
    public ClientProfileResponse getMyProfile(Long clientId) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Client not found: " + clientId));
        // clientMapper runs inside @Transactional — lazy chargeClientele access is safe (OSIV OFF)
        return clientMapper.toProfileResponse(client);
    }

    /**
     * Apply a partial update to the client's personal fields (USER-01, D-09).
     *
     * Only non-null fields in the request are applied (MapStruct
     * NullValuePropertyMappingStrategy.IGNORE). A client sending just {"phone": "..."}
     * does not overwrite their name, CIN, or other fields.
     *
     * No explicit save() call — the managed entity is dirty-checked at commit.
     *
     * @param clientId the authenticated client's ID
     * @param request  nullable personal fields to patch
     * @return full ClientProfileResponse after the update (D-09)
     * @throws ResourceNotFoundException if client not found (→ 404)
     */
    public ClientProfileResponse updatePersonal(Long clientId, PatchPersonalRequest request) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Client not found: " + clientId));
        clientMapper.updatePersonal(request, client);    // mutates managed entity in-place
        // No save() — Hibernate issues UPDATE at transaction commit (RESEARCH Q3)
        return clientMapper.toProfileResponse(client);   // runs inside transaction (OSIV OFF)
    }

    /**
     * Apply a partial update to the client's financial fields (USER-02, D-09).
     *
     * Only non-null fields applied (same NullValuePropertyMappingStrategy.IGNORE semantics).
     * No save() call — Hibernate dirty-check handles the UPDATE at commit.
     *
     * @param clientId the authenticated client's ID
     * @param request  nullable financial fields to patch
     * @return full ClientProfileResponse after the update (D-09)
     * @throws ResourceNotFoundException if client not found (→ 404)
     */
    public ClientProfileResponse updateFinancial(Long clientId, PatchFinancialRequest request) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Client not found: " + clientId));
        clientMapper.updateFinancial(request, client);   // mutates managed entity in-place
        // No save() — Hibernate issues UPDATE at transaction commit (RESEARCH Q3)
        return clientMapper.toProfileResponse(client);   // runs inside transaction (OSIV OFF)
    }
}

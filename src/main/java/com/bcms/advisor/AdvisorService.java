package com.bcms.advisor;

import com.bcms.client.ClientRepository;
import com.bcms.client.dto.ClientProfileResponse;
import com.bcms.client.dto.ClientSummaryResponse;
import com.bcms.client.mapper.ClientMapper;
import com.bcms.entity.Client;
import com.bcms.exception.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Advisor service: read-only access to clients assigned to the calling advisor.
 *
 * Implements USER-03 (advisor profile view) and USER-04 (paginated client list).
 * All methods are @Transactional(readOnly = true) so lazy chargeClientele access
 * inside ClientMapper.toSummary() and toProfileResponse() runs inside an open
 * Hibernate session (OSIV is OFF — spring.jpa.open-in-view=false).
 *
 * Threat mitigations:
 *  T-03-04: getClientProfile uses findByIdAndChargeClienteleId — non-assigned clients
 *           are indistinguishable from non-existent ones (404, no cross-portfolio read)
 *  T-03-05: 404 (not 403) hides whether the client id exists at all (security-conservative)
 *  D-11:    getAssignedClients uses findByChargeClienteleId — unassigned clients
 *           (charge_clientele_id IS NULL) are excluded naturally by the WHERE clause
 *
 * Constructor injection — no @Autowired field injection (CLAUDE.md).
 * No ChargeClienteleRepository needed — all reads go through ClientRepository.
 */
@Service
public class AdvisorService {

    private final ClientRepository clientRepository;
    private final ClientMapper clientMapper;

    public AdvisorService(ClientRepository clientRepository, ClientMapper clientMapper) {
        this.clientRepository = clientRepository;
        this.clientMapper = clientMapper;
    }

    /**
     * Return a paginated list of clients assigned to the given advisor (USER-04, D-05).
     *
     * page.map(clientMapper::toSummary) runs inside the @Transactional session so
     * lazy chargeClientele access in toSummary is safe (OSIV OFF, PATTERNS.md).
     * Do NOT move the map() call to the controller — that would be outside the transaction.
     *
     * D-11: unassigned clients (charge_clientele_id IS NULL) are excluded by the
     * derived query — no explicit null-filter needed.
     *
     * @param advisorId the authenticated advisor's ID (from @AuthenticationPrincipal)
     * @param pageable  pagination parameters (default: page=0, size=20 from controller)
     * @return page of ClientSummaryResponse; pagination metadata preserved from repository
     */
    @Transactional(readOnly = true)
    public Page<ClientSummaryResponse> getAssignedClients(Long advisorId, Pageable pageable) {
        Page<Client> clients = clientRepository.findByChargeClienteleId(advisorId, pageable);
        return clients.map(clientMapper::toSummary);
    }

    /**
     * Return the full profile for a specific client assigned to the given advisor (USER-03, D-08).
     *
     * Security-conservative lookup: findByIdAndChargeClienteleId binds the query to
     * advisorId — a client of another advisor resolves to 404 exactly like a non-existent
     * client, leaking no information (T-03-04, T-03-05).
     *
     * Never use findById(clientId) followed by a manual ownership check — that pattern
     * leaks client existence to unauthorized advisors via timing differences.
     *
     * @param advisorId the authenticated advisor's ID (from @AuthenticationPrincipal)
     * @param clientId  the client to look up (untrusted path parameter)
     * @return full ClientProfileResponse including financial data (D-08)
     * @throws ResourceNotFoundException if clientId does not exist OR is not assigned to advisorId
     */
    @Transactional(readOnly = true)
    public ClientProfileResponse getClientProfile(Long advisorId, Long clientId) {
        Client client = clientRepository.findByIdAndChargeClienteleId(clientId, advisorId)
                .orElseThrow(() -> new ResourceNotFoundException("Client not found: " + clientId));
        return clientMapper.toProfileResponse(client);
    }
}

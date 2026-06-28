package com.bcms.advisor;

import com.bcms.client.ClientRepository;
import com.bcms.client.dto.ClientProfileResponse;
import com.bcms.client.dto.ClientSummaryResponse;
import com.bcms.client.mapper.ClientMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/**
 * Stub — implementation intentionally incomplete so AdvisorServiceTest fails (TDD RED phase).
 * Real implementation replaces this in the GREEN commit.
 */
@Service
public class AdvisorService {

    private final ClientRepository clientRepository;
    private final ClientMapper clientMapper;

    public AdvisorService(ClientRepository clientRepository, ClientMapper clientMapper) {
        this.clientRepository = clientRepository;
        this.clientMapper = clientMapper;
    }

    public Page<ClientSummaryResponse> getAssignedClients(Long advisorId, Pageable pageable) {
        throw new UnsupportedOperationException("Not yet implemented");
    }

    public ClientProfileResponse getClientProfile(Long advisorId, Long clientId) {
        throw new UnsupportedOperationException("Not yet implemented");
    }
}

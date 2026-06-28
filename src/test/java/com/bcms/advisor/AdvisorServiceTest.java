package com.bcms.advisor;

import com.bcms.client.ClientRepository;
import com.bcms.client.dto.ClientProfileResponse;
import com.bcms.client.dto.ClientSummaryResponse;
import com.bcms.client.mapper.ClientMapper;
import com.bcms.entity.Client;
import com.bcms.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Unit tests for AdvisorService — USER-03, USER-04.
 *
 * No Spring context — pure Mockito unit test.
 * Covers three behavior cases from the plan:
 *  1. getAssignedClients returns mapped page preserving pagination metadata
 *  2. getClientProfile for an assigned client returns ClientProfileResponse
 *  3. getClientProfile for a non-assigned or non-existent client throws ResourceNotFoundException
 *
 * Threat coverage:
 *  T-03-04: findByIdAndChargeClienteleId binds lookup to caller's advisorId — non-assigned → 404
 *  T-03-05: 404 (not 403) hides whether the client id exists at all
 */
@ExtendWith(MockitoExtension.class)
class AdvisorServiceTest {

    @Mock
    private ClientRepository clientRepository;

    @Mock
    private ClientMapper clientMapper;

    @InjectMocks
    private AdvisorService advisorService;

    // ────────────────────────────────────────────────────────────────────────
    // Test 1: getAssignedClients returns mapped page with pagination metadata (USER-04)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void getAssignedClients_returnsMappedPage() {
        // Arrange
        Long advisorId = 1L;
        Pageable pageable = PageRequest.of(0, 20);

        Client mockClient = new Client();
        mockClient.setEmail("client@test.com");

        ClientSummaryResponse mockSummary = ClientSummaryResponse.builder()
                .clientId(10L)
                .fullName("Jean Dupont")
                .email("client@test.com")
                .build();

        Page<Client> clientPage = new PageImpl<>(List.of(mockClient), pageable, 1L);

        when(clientRepository.findByChargeClienteleId(advisorId, pageable)).thenReturn(clientPage);
        when(clientMapper.toSummary(mockClient)).thenReturn(mockSummary);

        // Act
        Page<ClientSummaryResponse> result = advisorService.getAssignedClients(advisorId, pageable);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(1L);
        assertThat(result.getContent().get(0).getEmail()).isEqualTo("client@test.com");
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 2: getClientProfile for an assigned client returns ClientProfileResponse (USER-03)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void getClientProfile_assignedClient_returnsProfile() {
        // Arrange
        Long advisorId = 1L;
        Long clientId = 10L;

        Client mockClient = new Client();
        mockClient.setEmail("client@test.com");

        ClientProfileResponse mockProfile = new ClientProfileResponse();

        when(clientRepository.findByIdAndChargeClienteleId(clientId, advisorId))
                .thenReturn(Optional.of(mockClient));
        when(clientMapper.toProfileResponse(mockClient)).thenReturn(mockProfile);

        // Act
        ClientProfileResponse result = advisorService.getClientProfile(advisorId, clientId);

        // Assert
        assertThat(result).isNotNull();
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 3: getClientProfile for non-assigned client throws ResourceNotFoundException (T-03-04, T-03-05)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void getClientProfile_notAssigned_throwsResourceNotFoundException() {
        // Arrange
        Long advisorId = 1L;
        Long clientId = 99L;

        when(clientRepository.findByIdAndChargeClienteleId(clientId, advisorId))
                .thenReturn(Optional.empty());

        // Act + Assert — T-03-04: 404 hides cross-portfolio access; T-03-05: 404 not 403
        assertThatThrownBy(() -> advisorService.getClientProfile(advisorId, clientId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }
}

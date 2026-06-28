package com.bcms.client;

import com.bcms.client.dto.ClientProfileResponse;
import com.bcms.client.dto.PatchFinancialRequest;
import com.bcms.client.dto.PatchPersonalRequest;
import com.bcms.client.mapper.ClientMapper;
import com.bcms.entity.Client;
import com.bcms.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for ClientService — USER-01, USER-02.
 *
 * No Spring context — pure Mockito unit test (same pattern as AuthServiceTest).
 * Covers four behavior cases from the plan:
 *  1. getMyProfile returns ClientProfileResponse for found client
 *  2. getMyProfile throws ResourceNotFoundException for missing client
 *  3. updatePersonal applies mapper and returns profile; never calls save()
 *  4. updateFinancial applies mapper and returns profile; never calls save()
 */
@ExtendWith(MockitoExtension.class)
class ClientServiceTest {

    @Mock
    private ClientRepository clientRepository;

    @Mock
    private ClientMapper clientMapper;

    @InjectMocks
    private ClientService clientService;

    // ─────────────────────────────────────────────────────────────────────────
    // Test 1: getMyProfile returns the mapped ClientProfileResponse (USER-01)
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void getMyProfile_returnsClientProfileResponse() {
        // Arrange
        Client mockClient = new Client();
        mockClient.setEmail("client@test.com");

        ClientProfileResponse mockResponse = new ClientProfileResponse();
        mockResponse.setEmail("client@test.com");

        when(clientRepository.findById(1L)).thenReturn(Optional.of(mockClient));
        when(clientMapper.toProfileResponse(mockClient)).thenReturn(mockResponse);

        // Act
        ClientProfileResponse result = clientService.getMyProfile(1L);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getEmail()).isEqualTo("client@test.com");
        verify(clientMapper).toProfileResponse(mockClient);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Test 2: getMyProfile with missing client throws ResourceNotFoundException
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void getMyProfile_missingClient_throwsResourceNotFoundException() {
        // Arrange
        when(clientRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> clientService.getMyProfile(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Test 3: updatePersonal applies mapper; never calls clientRepository.save()
    //         (Hibernate dirty-check handles the UPDATE at commit)
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void updatePersonal_appliesMapperAndReturnsProfile() {
        // Arrange
        Client mockClient = new Client();
        mockClient.setEmail("client@test.com");
        mockClient.setFullName("Old Name");

        PatchPersonalRequest request = new PatchPersonalRequest();
        request.setFullName("New Name");

        ClientProfileResponse mockResponse = new ClientProfileResponse();
        mockResponse.setFullName("New Name");

        when(clientRepository.findById(1L)).thenReturn(Optional.of(mockClient));
        when(clientMapper.toProfileResponse(mockClient)).thenReturn(mockResponse);

        // Act
        ClientProfileResponse result = clientService.updatePersonal(1L, request);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getFullName()).isEqualTo("New Name");

        // Verify mapper was called to apply the patch
        verify(clientMapper).updatePersonal(request, mockClient);

        // CRITICAL: no explicit save() — Hibernate dirty-check handles the UPDATE
        verify(clientRepository, never()).save(any());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Test 4: updateFinancial applies mapper; never calls clientRepository.save()
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void updateFinancial_appliesMapperAndReturnsProfile() {
        // Arrange
        Client mockClient = new Client();
        mockClient.setEmail("client@test.com");

        PatchFinancialRequest request = new PatchFinancialRequest();
        request.setMonthlyIncome(new BigDecimal("3500.00"));

        ClientProfileResponse mockResponse = new ClientProfileResponse();
        mockResponse.setMonthlyIncome(new BigDecimal("3500.00"));

        when(clientRepository.findById(1L)).thenReturn(Optional.of(mockClient));
        when(clientMapper.toProfileResponse(mockClient)).thenReturn(mockResponse);

        // Act
        ClientProfileResponse result = clientService.updateFinancial(1L, request);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getMonthlyIncome()).isEqualByComparingTo("3500.00");

        // Verify mapper was called to apply the patch
        verify(clientMapper).updateFinancial(request, mockClient);

        // CRITICAL: no explicit save() — Hibernate dirty-check handles the UPDATE
        verify(clientRepository, never()).save(any());
    }
}

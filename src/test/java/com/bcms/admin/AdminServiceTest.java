package com.bcms.admin;

import com.bcms.admin.dto.CreateAdvisorRequest;
import com.bcms.auth.dto.AuthResponse;
import com.bcms.client.ClientRepository;
import com.bcms.client.dto.ClientSummaryResponse;
import com.bcms.client.mapper.ClientMapper;
import com.bcms.advisor.ChargeClienteleRepository;
import com.bcms.entity.ChargeClientele;
import com.bcms.entity.Client;
import com.bcms.entity.Role;
import com.bcms.exception.BcmsException;
import com.bcms.exception.ResourceNotFoundException;
import com.bcms.repository.UtilisateurRepository;
import com.bcms.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for AdminService — USER-05, USER-06.
 *
 * No Spring context — pure Mockito unit test.
 * Covers four behavior cases from the plan:
 *  1. createAdvisor(new email) saves ChargeClientele with ROLE_CHARGE and returns AuthResponse
 *  2. createAdvisor(duplicate email) throws BcmsException; no save
 *  3. assignClient(both present) updates chargeClientele FK; no clientRepository.save()
 *  4. assignClient(missing client) throws ResourceNotFoundException
 */
@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private ChargeClienteleRepository chargeClienteleRepository;

    @Mock
    private ClientRepository clientRepository;

    @Mock
    private ClientMapper clientMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @InjectMocks
    private AdminService adminService;

    // ────────────────────────────────────────────────────────────────────────
    // Test 1: createAdvisor with new email saves ChargeClientele and returns AuthResponse
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void createAdvisor_newEmail_savesChargeClienteleAndReturnsAuthResponse() {
        // Arrange
        CreateAdvisorRequest request = new CreateAdvisorRequest();
        request.setEmail("new.advisor@bank.com");
        request.setPassword("Secure@123");
        request.setMatricule("ADV-001");
        request.setDepartment("Loans");

        when(utilisateurRepository.existsByEmail("new.advisor@bank.com")).thenReturn(false);
        when(passwordEncoder.encode("Secure@123")).thenReturn("$2a$12$encodedHash");
        when(chargeClienteleRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(jwtTokenProvider.generateToken(any())).thenReturn("mocked.jwt.token");

        // Act
        AuthResponse response = adminService.createAdvisor(request);

        // Assert: response shape (D-07, D-12)
        assertThat(response).isNotNull();
        assertThat(response.getToken()).isEqualTo("mocked.jwt.token");
        assertThat(response.getType()).isEqualTo("Bearer");
        assertThat(response.getExpiresIn()).isEqualTo(1800L);
        assertThat(response.getRole()).isEqualTo("ROLE_CHARGE");

        // Assert: saved advisor has ROLE_CHARGE and BCrypt-encoded password (T-03-08, AUTH-04)
        ArgumentCaptor<ChargeClientele> advisorCaptor = ArgumentCaptor.forClass(ChargeClientele.class);
        verify(chargeClienteleRepository).save(advisorCaptor.capture());
        ChargeClientele savedAdvisor = advisorCaptor.getValue();

        assertThat(savedAdvisor.getRole()).isEqualTo(Role.ROLE_CHARGE);
        assertThat(savedAdvisor.getPassword()).isEqualTo("$2a$12$encodedHash");
        assertThat(savedAdvisor.getPassword()).isNotEqualTo("Secure@123");
        assertThat(savedAdvisor.getMatricule()).isEqualTo("ADV-001");
        assertThat(savedAdvisor.getDepartment()).isEqualTo("Loans");
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 2: createAdvisor with duplicate email throws BcmsException; no save
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void createAdvisor_duplicateEmail_throwsBcmsException() {
        // Arrange
        CreateAdvisorRequest request = new CreateAdvisorRequest();
        request.setEmail("existing@bank.com");
        request.setPassword("Secure@123");
        request.setMatricule("ADV-002");
        request.setDepartment("Credit");

        when(utilisateurRepository.existsByEmail("existing@bank.com")).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> adminService.createAdvisor(request))
                .isInstanceOf(BcmsException.class)
                .hasMessageContaining("existing@bank.com");

        // No save should occur
        verify(chargeClienteleRepository, never()).save(any());
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 3: assignClient with both present updates FK; no clientRepository.save()
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void assignClient_updatesChargeClienteleFK() {
        // Arrange
        Client client = new Client();
        client.setEmail("client@test.com");

        ChargeClientele advisor = new ChargeClientele();
        advisor.setEmail("advisor@bank.com");
        advisor.setRole(Role.ROLE_CHARGE);

        ClientSummaryResponse summaryResponse = ClientSummaryResponse.builder()
                .clientId(1L)
                .email("client@test.com")
                .assignedAdvisorId(2L)
                .build();

        when(clientRepository.findById(1L)).thenReturn(Optional.of(client));
        when(chargeClienteleRepository.findById(2L)).thenReturn(Optional.of(advisor));
        when(clientMapper.toSummary(client)).thenReturn(summaryResponse);

        // Act
        ClientSummaryResponse result = adminService.assignClient(1L, 2L);

        // Assert: chargeClientele FK updated (D-10, silent re-assign)
        assertThat(client.getChargeClientele()).isEqualTo(advisor);

        // Assert: toSummary called with the updated client
        verify(clientMapper).toSummary(client);

        // Assert: no clientRepository.save() (managed entity dirty-check)
        verify(clientRepository, never()).save(any());

        assertThat(result).isNotNull();
        assertThat(result.getAssignedAdvisorId()).isEqualTo(2L);
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 4: assignClient with missing client throws ResourceNotFoundException
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void assignClient_missingClient_throwsResourceNotFoundException() {
        // Arrange
        when(clientRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> adminService.assignClient(99L, 1L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }
}

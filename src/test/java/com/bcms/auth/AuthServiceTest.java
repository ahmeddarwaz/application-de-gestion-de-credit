package com.bcms.auth;

import com.bcms.auth.dto.AuthResponse;
import com.bcms.auth.dto.LoginRequest;
import com.bcms.auth.dto.RegisterRequest;
import com.bcms.entity.Client;
import com.bcms.entity.Role;
import com.bcms.exception.BcmsException;
import com.bcms.repository.UtilisateurRepository;
import com.bcms.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for AuthService — AUTH-01, AUTH-04.
 *
 * No Spring context — pure Mockito unit test.
 * Covers four behavior cases from the plan:
 *  1. login(valid) returns AuthResponse with token/type/expiresIn/role
 *  2. register(new email) saves Client + returns AuthResponse
 *  3. register(duplicate email) throws BcmsException
 *  4. register encodes password via BCrypt (never persists raw value)
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private AuthenticationManager authenticationManager;

    @InjectMocks
    private AuthService authService;

    // ────────────────────────────────────────────────────────────────────────
    // Test 1: login with valid credentials returns AuthResponse (AUTH-01)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void login_withValidCredentials_returnsToken() {
        // Arrange
        Client mockUser = new Client();
        mockUser.setEmail("user@test.com");
        mockUser.setRole(Role.ROLE_CLIENT);

        Authentication mockAuth = new UsernamePasswordAuthenticationToken(
                mockUser, null, mockUser.getAuthorities());

        LoginRequest request = new LoginRequest();
        request.setEmail("user@test.com");
        request.setPassword("Password@123");

        when(authenticationManager.authenticate(any())).thenReturn(mockAuth);
        when(jwtTokenProvider.generateToken(mockUser)).thenReturn("mocked.jwt.token");

        // Act
        AuthResponse response = authService.login(request);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getToken()).isEqualTo("mocked.jwt.token");
        assertThat(response.getType()).isEqualTo("Bearer");
        assertThat(response.getExpiresIn()).isEqualTo(1800L);
        assertThat(response.getRole()).isEqualTo("ROLE_CLIENT");
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 2: register with new email saves Client and returns AuthResponse (AUTH-01)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void register_withNewEmail_returnsToken() {
        // Arrange
        RegisterRequest request = new RegisterRequest();
        request.setEmail("new@test.com");
        request.setPassword("Password@123");
        request.setNom("Jean");
        request.setPrenom("Dupont");

        when(utilisateurRepository.findByEmail("new@test.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("Password@123")).thenReturn("$2a$12$encodedHash");
        when(utilisateurRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(jwtTokenProvider.generateToken(any())).thenReturn("mocked.jwt.token");

        // Act
        AuthResponse response = authService.register(request);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getToken()).isEqualTo("mocked.jwt.token");
        assertThat(response.getType()).isEqualTo("Bearer");
        assertThat(response.getExpiresIn()).isEqualTo(1800L);
        assertThat(response.getRole()).isEqualTo("ROLE_CLIENT");
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 3: register with duplicate email throws BcmsException (T-02-15)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void register_withDuplicateEmail_throwsBcmsException() {
        // Arrange
        RegisterRequest request = new RegisterRequest();
        request.setEmail("existing@test.com");
        request.setPassword("Password@123");
        request.setNom("Jean");
        request.setPrenom("Dupont");

        Client existingUser = new Client();
        existingUser.setEmail("existing@test.com");

        when(utilisateurRepository.findByEmail("existing@test.com"))
                .thenReturn(Optional.of(existingUser));

        // Act + Assert
        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(BcmsException.class)
                .hasMessageContaining("existing@test.com");
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 4: register BCrypt-encodes password — never persists raw value (AUTH-04)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void register_passwordStoredAsBcrypt() {
        // Arrange
        RegisterRequest request = new RegisterRequest();
        request.setEmail("new@test.com");
        request.setPassword("RawPassword@123");
        request.setNom("Marie");
        request.setPrenom("Curie");

        when(utilisateurRepository.findByEmail("new@test.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("RawPassword@123")).thenReturn("$2a$12$bcryptHash");
        when(utilisateurRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(jwtTokenProvider.generateToken(any())).thenReturn("mocked.jwt.token");

        // Act
        authService.register(request);

        // Assert: passwordEncoder.encode was called with the raw password
        verify(passwordEncoder).encode("RawPassword@123");

        // Assert: the persisted Client has the encoded password, NOT the raw value
        ArgumentCaptor<Client> clientCaptor = ArgumentCaptor.forClass(Client.class);
        verify(utilisateurRepository).save(clientCaptor.capture());
        Client savedClient = clientCaptor.getValue();

        assertThat(savedClient.getPassword()).isEqualTo("$2a$12$bcryptHash");
        assertThat(savedClient.getPassword()).isNotEqualTo("RawPassword@123");
        assertThat(savedClient.getRole()).isEqualTo(Role.ROLE_CLIENT);
    }
}

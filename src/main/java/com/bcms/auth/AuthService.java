package com.bcms.auth;

import com.bcms.auth.dto.AuthResponse;
import com.bcms.auth.dto.LoginRequest;
import com.bcms.auth.dto.RegisterRequest;
import com.bcms.entity.Client;
import com.bcms.entity.Role;
import com.bcms.entity.Utilisateur;
import com.bcms.exception.BcmsException;
import com.bcms.repository.UtilisateurRepository;
import com.bcms.security.JwtTokenProvider;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Authentication service: login and registration business logic.
 *
 * Threat mitigations:
 *  T-02-12: Delegates credential check to AuthenticationManager (no custom comparison)
 *  T-02-13: passwordEncoder.encode() before persist; raw values never logged
 *  T-02-14: register() hard-codes ROLE_CLIENT — clients cannot self-escalate
 *  T-02-15: findByEmail check throws BcmsException before any save (duplicate-email guard)
 *
 * Constructor injection used throughout (no @Autowired field — RESEARCH Pitfall 4).
 * All imports are jakarta and spring namespaces (never javax.*).
 */
@Service
@Transactional
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(AuthenticationManager authenticationManager,
                       JwtTokenProvider jwtTokenProvider,
                       UtilisateurRepository utilisateurRepository,
                       PasswordEncoder passwordEncoder) {
        this.authenticationManager = authenticationManager;
        this.jwtTokenProvider = jwtTokenProvider;
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Authenticate an existing user and return a JWT response.
     *
     * Delegates to AuthenticationManager which invokes DaoAuthenticationProvider
     * and BCrypt password comparison — no custom credential logic here (T-02-12).
     *
     * @param request login credentials (email + password)
     * @return AuthResponse with JWT token, type, expiresIn, role (D-07)
     */
    public AuthResponse login(LoginRequest request) {
        // Delegate to Spring Security — throws AuthenticationException on bad credentials
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getEmail(), request.getPassword()));

        Utilisateur user = (Utilisateur) auth.getPrincipal();
        String token = jwtTokenProvider.generateToken(user);
        return buildAuthResponse(token, user);
    }

    /**
     * Register a new Client account and return an immediately usable JWT.
     *
     * Security invariants (D-13):
     *  - Role is HARD-CODED to ROLE_CLIENT — clients cannot self-register as advisors
     *  - Password is BCrypt-encoded before persistence (AUTH-04)
     *  - Raw password is NEVER logged (T-02-13)
     *
     * @param request registration data (email, password, nom, prenom)
     * @return AuthResponse with JWT for the newly created Client
     * @throws BcmsException if the email is already registered
     */
    public AuthResponse register(RegisterRequest request) {
        // T-02-15: duplicate-email guard — reject before any save
        if (utilisateurRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new BcmsException("Email already in use: " + request.getEmail());
        }

        Client client = new Client();
        client.setEmail(request.getEmail());
        client.setPassword(passwordEncoder.encode(request.getPassword())); // AUTH-04: BCrypt encode
        client.setRole(Role.ROLE_CLIENT); // D-13: ROLE_CLIENT only — never advisor
        client.setFullName(request.getNom() + " " + request.getPrenom());
        utilisateurRepository.save(client);

        String token = jwtTokenProvider.generateToken(client);
        return buildAuthResponse(token, client);
    }

    /**
     * Build the standard JWT response shape (D-07).
     * expiresIn is a fixed constant matching jwt.expiration-seconds (1800s = 30 min).
     * Never include the token string in any log call (T-02-13).
     */
    private AuthResponse buildAuthResponse(String token, Utilisateur user) {
        return AuthResponse.builder()
                .token(token)
                .type("Bearer")
                .expiresIn(1800L) // D-07: 30 min, matches jwt.expiration-seconds
                .role(user.getRole().name())
                .build();
    }
}

package com.bcms.admin;

import com.bcms.admin.dto.CreateAdvisorRequest;
import com.bcms.advisor.ChargeClienteleRepository;
import com.bcms.auth.dto.AuthResponse;
import com.bcms.client.ClientRepository;
import com.bcms.client.dto.ClientSummaryResponse;
import com.bcms.client.mapper.ClientMapper;
import com.bcms.entity.ChargeClientele;
import com.bcms.entity.Client;
import com.bcms.entity.Role;
import com.bcms.exception.BcmsException;
import com.bcms.exception.ResourceNotFoundException;
import com.bcms.repository.UtilisateurRepository;
import com.bcms.security.JwtTokenProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin service: advisor account creation and client assignment.
 *
 * Implements USER-05 (admin creates a ROLE_CHARGE advisor account) and
 * USER-06 (admin assigns a client to an advisor).
 *
 * Security invariants:
 *  T-03-07: Endpoints are guarded by @PreAuthorize("hasRole('ADMIN')") in AdminController;
 *           ROLE_CHARGE and ROLE_CLIENT tokens get 403.
 *  T-03-08: createAdvisor hard-codes ROLE_CHARGE — CreateAdvisorRequest has no role field,
 *           so the caller cannot escalate privileges or mint a ROLE_ADMIN account.
 *  T-03-10: @Size(min=8) on CreateAdvisorRequest.password + BCrypt encoding (AUTH-04).
 *  D-10:    assignClient is a silent re-assign — no 409 if client is already assigned.
 *
 * All mutations are @Transactional at class level. No try/catch — exceptions
 * propagate to GlobalExceptionHandler (BcmsException → 409, ResourceNotFoundException → 404).
 * Constructor injection only — no @Autowired field injection (CLAUDE.md).
 * All imports are jakarta-free; Spring namespaces only (never javax.*).
 */
@Service
@Transactional
public class AdminService {

    private final UtilisateurRepository utilisateurRepository;
    private final ChargeClienteleRepository chargeClienteleRepository;
    private final ClientRepository clientRepository;
    private final ClientMapper clientMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AdminService(UtilisateurRepository utilisateurRepository,
                        ChargeClienteleRepository chargeClienteleRepository,
                        ClientRepository clientRepository,
                        ClientMapper clientMapper,
                        PasswordEncoder passwordEncoder,
                        JwtTokenProvider jwtTokenProvider) {
        this.utilisateurRepository = utilisateurRepository;
        this.chargeClienteleRepository = chargeClienteleRepository;
        this.clientRepository = clientRepository;
        this.clientMapper = clientMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    /**
     * Create a new advisor account and return an immediately usable JWT (USER-05, D-12).
     *
     * Mirrors AuthService.register() for the ROLE_CHARGE case:
     *  - Duplicate-email guard throws BcmsException (409) before any save
     *  - Role is hard-coded ROLE_CHARGE — T-03-08: caller cannot mint ROLE_ADMIN
     *  - Password BCrypt-encoded (AUTH-04)
     *  - Returns AuthResponse with a valid JWT the advisor can use immediately
     *
     * @param request validated advisor creation payload
     * @return AuthResponse with token, type "Bearer", expiresIn 1800, role "ROLE_CHARGE"
     * @throws BcmsException if the email is already registered (409)
     */
    public AuthResponse createAdvisor(CreateAdvisorRequest request) {
        // Duplicate-email guard — mirrors AuthService.register() (T-02-15 pattern)
        if (utilisateurRepository.existsByEmail(request.getEmail())) {
            throw new BcmsException("Email already in use: " + request.getEmail());
        }

        ChargeClientele advisor = new ChargeClientele();
        advisor.setEmail(request.getEmail());
        advisor.setPassword(passwordEncoder.encode(request.getPassword())); // AUTH-04: BCrypt
        advisor.setRole(Role.ROLE_CHARGE); // T-03-08: advisors are always ROLE_CHARGE
        advisor.setMatricule(request.getMatricule());
        advisor.setDepartment(request.getDepartment());
        chargeClienteleRepository.save(advisor);

        String token = jwtTokenProvider.generateToken(advisor);
        return AuthResponse.builder()
                .token(token)
                .type("Bearer")
                .expiresIn(1800L)
                .role(advisor.getRole().name())
                .build();
    }

    /**
     * Assign a client to an advisor (USER-06, D-10).
     *
     * Silent re-assign: if the client is already assigned to another advisor, the
     * chargeClientele FK is overwritten without a 409 conflict — this is intentional
     * per D-10. No explicit save call on clientRepository — the entity is managed inside
     * the @Transactional context and Hibernate dirty-checks at commit.
     *
     * @param clientId  the target client's ID (path variable, untrusted)
     * @param advisorId the destination advisor's ID (path variable, untrusted)
     * @return ClientSummaryResponse with the updated assignedAdvisorId
     * @throws ResourceNotFoundException if clientId or advisorId not found (404)
     */
    public ClientSummaryResponse assignClient(Long clientId, Long advisorId) {
        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Client not found: " + clientId));
        ChargeClientele advisor = chargeClienteleRepository.findById(advisorId)
                .orElseThrow(() -> new ResourceNotFoundException("Advisor not found: " + advisorId));
        client.setChargeClientele(advisor); // D-10: silent re-assign; no 409 check
        // No save() — managed entity dirty-check handles FK update at transaction commit
        return clientMapper.toSummary(client);
    }
}

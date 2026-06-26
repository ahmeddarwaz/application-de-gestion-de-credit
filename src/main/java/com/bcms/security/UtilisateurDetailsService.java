package com.bcms.security;

import com.bcms.repository.UtilisateurRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Spring Security UserDetailsService implementation for BCMS.
 *
 * Loads Utilisateur by email — Utilisateur.getUsername() returns email (Phase 1 design),
 * so Spring Security's principal name is the email address.
 *
 * Utilisateur already implements UserDetails, so no wrapper is needed.
 * Used by JwtAuthenticationFilter (Phase 2) and DaoAuthenticationProvider (SecurityConfig).
 *
 * Constructor injection used throughout (avoids circular dependency risk — RESEARCH Pitfall 4).
 * All imports are jakarta.* (not javax.*) per CLAUDE.md constraints.
 */
@Service
public class UtilisateurDetailsService implements UserDetailsService {

    private final UtilisateurRepository utilisateurRepository;

    public UtilisateurDetailsService(UtilisateurRepository utilisateurRepository) {
        this.utilisateurRepository = utilisateurRepository;
    }

    /**
     * Load user by email (Spring Security calls this with getUsername() which returns email).
     *
     * @param email the user's email address (used as principal name)
     * @return the Utilisateur entity (implements UserDetails — no wrapper needed)
     * @throws UsernameNotFoundException if no user exists with the given email
     */
    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "User not found with email: " + email));
        // Utilisateur already implements UserDetails — return directly with no wrapper (Phase 1 design)
    }
}

package com.bcms.repository;

import com.bcms.entity.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for Utilisateur (the JOINED-inheritance root).
 *
 * Derived query methods:
 * - findByEmail: used by UtilisateurDetailsService and DataInitializer
 * - existsByEmail: used by AuthService to detect duplicate registrations
 *
 * No custom @Query needed — Spring Data derives correct SQL from method name.
 * Works with both Client and ChargeClientele subtypes via JOINED inheritance.
 */
@Repository
public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

    /**
     * Loads a user by email — used by {@link com.bcms.security.UtilisateurDetailsService}.
     * Spring Data generates: SELECT * FROM utilisateur u JOIN client/charge_clientele ...
     * WHERE u.email = ?
     */
    Optional<Utilisateur> findByEmail(String email);

    /**
     * Checks for email uniqueness before registration — used by AuthService.
     * Spring Data generates: SELECT COUNT(*) > 0 FROM utilisateur WHERE email = ?
     */
    boolean existsByEmail(String email);
}

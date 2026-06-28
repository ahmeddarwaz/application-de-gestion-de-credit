package com.bcms.client;

import com.bcms.entity.Client;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for the Client sub-entity.
 *
 * Extends JpaRepository<Client, Long> — Spring Data JPA handles JOINED inheritance
 * transparently, generating queries that JOIN utilisateur + client tables and filter
 * by discriminator value ('CLIENT') automatically (RESEARCH Q4).
 *
 * Do NOT add Client-specific queries to UtilisateurRepository — this repository
 * is the single owner of all Client-typed derived queries.
 *
 * All imports are jakarta.* / Spring namespaces (never javax.*).
 */
@Repository
public interface ClientRepository extends JpaRepository<Client, Long> {

    /**
     * Paginated list of clients assigned to a specific advisor.
     *
     * Generated SQL (approximate):
     *   SELECT client.*, utilisateur.* FROM client
     *   JOIN utilisateur ON client.id = utilisateur.id
     *   WHERE client.charge_clientele_id = ?
     *   ORDER BY ... LIMIT ? OFFSET ?
     *
     * Unassigned clients (charge_clientele_id IS NULL) are excluded naturally.
     * Consumed by AdvisorService.getAssignedClients() (Plan 02).
     */
    Page<Client> findByChargeClienteleId(Long advisorId, Pageable pageable);

    /**
     * Find a client by ID only if they are assigned to the given advisor.
     *
     * Used as an authorization check in GET /advisor/clients/{clientId}:
     * returns empty if the client exists but is NOT assigned to the requesting advisor,
     * causing a 404 (security-conservative: hides client existence, RESEARCH Q4).
     * Consumed by AdvisorService.getClientProfile() (Plan 02).
     */
    Optional<Client> findByIdAndChargeClienteleId(Long clientId, Long advisorId);
}

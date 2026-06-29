package com.bcms.advisor;

import com.bcms.entity.ChargeClientele;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the ChargeClientele sub-entity.
 *
 * Extends JpaRepository<ChargeClientele, Long> — Spring Data JPA handles
 * JOINED inheritance transparently, generating queries that JOIN utilisateur +
 * charge_clientele tables and filter by discriminator value ('CHARGE').
 *
 * No extra methods needed — JpaRepository.findById(Long) and save(ChargeClientele)
 * are sufficient for AdminService:
 *  - AdminService.createAdvisor() uses save() to persist the new advisor
 *  - AdminService.assignClient() uses findById() to load the advisor for FK assignment
 *
 * Do NOT add ChargeClientele-specific queries to UtilisateurRepository — this
 * repository is the single owner of all ChargeClientele-typed derived queries.
 *
 * All imports are Spring namespaces only (never javax.*).
 */
@Repository
public interface ChargeClienteleRepository extends JpaRepository<ChargeClientele, Long> {
    // JpaRepository.findById(Long) and save(ChargeClientele) are sufficient.
    // AdminService.assignClient() loads by ID; AdminService.createAdvisor() saves.
}

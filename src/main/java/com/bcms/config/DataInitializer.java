package com.bcms.config;

import com.bcms.entity.ChargeClientele;
import com.bcms.entity.Client;
import com.bcms.entity.Role;
import com.bcms.repository.UtilisateurRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent startup seeder for demo users (D-03, D-04).
 *
 * Implements ApplicationRunner so it runs after the Spring context is fully initialized
 * (including Flyway migrations). No @Order — Spring Boot's default lifecycle is sufficient
 * because ApplicationRunner beans run AFTER all CommandLineRunner + ApplicationContextRefreshed
 * events, which includes Flyway's FlywayMigrationInitializer (RESEARCH Pitfall 5).
 *
 * Seeds (D-03):
 *  - admin@bcms.com    (ROLE_ADMIN — administrator, promoted by V4 migration, D-02)
 *  - advisor1@bcms.com (ROLE_CHARGE)
 *  - advisor2@bcms.com (ROLE_CHARGE)
 *  - client1@bcms.com  (ROLE_CLIENT, fullName: Claire Leroy)
 *  - client2@bcms.com  (ROLE_CLIENT, fullName: David Morin)
 *  - client3@bcms.com  (ROLE_CLIENT, fullName: Eva Blanc)
 *
 * Security invariants:
 *  D-04: findByEmail idempotency guard — skips seed if user already exists
 *  AUTH-04: passwordEncoder.encode() (BCrypt factor 12) — raw passwords never persisted
 *  T-02-13: raw passwords in code comments only — never logged
 *
 * ChargeClientele has NO nom/prenom fields — advisors are seeded with email/password/role only.
 * Client has fullName — clients are seeded with email/password/role/fullName.
 *
 * All imports are jakarta and spring namespaces (never javax.*).
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UtilisateurRepository utilisateurRepository,
                           PasswordEncoder passwordEncoder) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Seed demo users on every application startup.
     *
     * @Transactional ensures save() has an active transaction (RESEARCH Pitfall 5).
     * Idempotent: each seedAdvisor/seedClient call checks findByEmail before saving (D-04).
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // D-03: 1 admin + 2 advisors + 3 clients
        // D-05: raw passwords in comments only — stored as BCrypt hashes
        seedAdmin("admin@bcms.com",      "Admin@123");    // D-02: admin persona = ROLE_ADMIN (Phase 3)
        seedAdvisor("advisor1@bcms.com", "Advisor@123");
        seedAdvisor("advisor2@bcms.com", "Advisor@123");
        seedClient("client1@bcms.com",   "Client@123",   "Claire Leroy");
        seedClient("client2@bcms.com",   "Client@123",   "David Morin");
        seedClient("client3@bcms.com",   "Client@123",   "Eva Blanc");
    }

    /**
     * Seed the administrator account if not already present (D-02, Phase 3).
     *
     * admin@bcms.com is a ChargeClientele sub-row with ROLE_ADMIN — it stays a
     * charge_clientele table row so the V4 migration needs no schema change.
     * On existing DBs, V4 UPDATE promotes the existing ROLE_CHARGE row to ROLE_ADMIN
     * before this method runs; the idempotency guard then skips the save.
     * On fresh DBs, the UPDATE is a no-op (0 rows) and this method creates the row.
     *
     * @param email       admin's login email
     * @param rawPassword plain-text password (only in code comments — BCrypt-encoded before save)
     */
    private void seedAdmin(String email, String rawPassword) {
        // D-04: idempotency guard — skip if already seeded (or promoted by V4)
        if (utilisateurRepository.findByEmail(email).isPresent()) {
            log.debug("Seed skip (admin already exists): {}", email);
            return;
        }
        ChargeClientele admin = new ChargeClientele();
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(rawPassword)); // AUTH-04: BCrypt factor 12
        admin.setRole(Role.ROLE_ADMIN);   // D-02: admin is ROLE_ADMIN from Phase 3 onward
        utilisateurRepository.save(admin);
        log.info("Seeded admin: {}", email);
    }

    /**
     * Seed a single ChargeClientele (bank advisor) if not already present.
     *
     * ChargeClientele fields (from entity): matricule, department (no nom/prenom).
     * Advisor-specific fields are left null here — they are set via profile management in
     * later phases. Only email, password, and role are required for authentication.
     *
     * @param email       advisor's login email
     * @param rawPassword plain-text password (only in code comments — BCrypt-encoded before save)
     */
    private void seedAdvisor(String email, String rawPassword) {
        // D-04: idempotency guard — skip if already seeded
        if (utilisateurRepository.findByEmail(email).isPresent()) {
            log.debug("Seed skip (advisor already exists): {}", email);
            return;
        }
        ChargeClientele advisor = new ChargeClientele();
        advisor.setEmail(email);
        advisor.setPassword(passwordEncoder.encode(rawPassword)); // AUTH-04: BCrypt factor 12
        advisor.setRole(Role.ROLE_CHARGE);
        // ChargeClientele has no nom/prenom fields — do NOT set them
        utilisateurRepository.save(advisor);
        log.info("Seeded advisor: {}", email);
    }

    /**
     * Seed a single Client if not already present.
     *
     * @param email       client's login email
     * @param rawPassword plain-text password (only in code comments — BCrypt-encoded before save)
     * @param fullName    display name combined from nom + prenom
     */
    private void seedClient(String email, String rawPassword, String fullName) {
        // D-04: idempotency guard — skip if already seeded
        if (utilisateurRepository.findByEmail(email).isPresent()) {
            log.debug("Seed skip (client already exists): {}", email);
            return;
        }
        Client client = new Client();
        client.setEmail(email);
        client.setPassword(passwordEncoder.encode(rawPassword)); // AUTH-04: BCrypt factor 12
        client.setRole(Role.ROLE_CLIENT);
        client.setFullName(fullName);
        utilisateurRepository.save(client);
        log.info("Seeded client: {}", email);
    }
}

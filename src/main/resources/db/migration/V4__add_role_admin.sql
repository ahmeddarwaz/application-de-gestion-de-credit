-- =============================================================================
-- V4__add_role_admin.sql
-- Introduce ROLE_ADMIN as a valid role value (D-01, D-02).
--
-- Changes:
--  1. Drop the V3 CHECK constraint (utilisateur_role_check) — only allows
--     ROLE_CLIENT and ROLE_CHARGE.
--  2. Add a replacement CHECK constraint that also allows ROLE_ADMIN.
--  3. Promote admin@bcms.com from ROLE_CHARGE to ROLE_ADMIN.
--
-- Notes:
--  - No table structure changes — admin@bcms.com remains a charge_clientele
--    sub-row (D-02). Only the utilisateur.role column value is updated.
--  - The UPDATE is idempotent on a fresh DB: 0 rows touched, no error.
--    DataInitializer.seedAdmin() creates admin@bcms.com as ROLE_ADMIN after
--    Flyway completes (Spring Boot lifecycle guarantee: ApplicationRunner runs
--    after FlywayMigrationInitializer, RESEARCH Pitfall 5).
-- =============================================================================

ALTER TABLE utilisateur
    DROP CONSTRAINT utilisateur_role_check;

ALTER TABLE utilisateur
    ADD CONSTRAINT utilisateur_role_check
        CHECK (role IN ('ROLE_CLIENT', 'ROLE_CHARGE', 'ROLE_ADMIN'));

-- Idempotent: UPDATE 0 rows on fresh DB (admin@bcms.com not yet seeded);
-- DataInitializer.seedAdmin() seeds it as ROLE_ADMIN on first startup.
UPDATE utilisateur
SET role = 'ROLE_ADMIN'
WHERE email = 'admin@bcms.com';

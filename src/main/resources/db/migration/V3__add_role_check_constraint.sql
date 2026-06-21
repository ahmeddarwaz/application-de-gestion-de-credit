-- =============================================================================
-- V3__add_role_check_constraint.sql
-- Add CHECK constraint on utilisateur.role to enforce valid enum values at
-- the database level.
--
-- Reason: ROLE_ADMIN was removed from the Role enum (v1 scope only supports
-- ROLE_CLIENT and ROLE_CHARGE). Without this constraint, any direct database
-- write or migration error could insert an invalid role string, causing
-- Hibernate to throw IllegalArgumentException when hydrating that row.
-- =============================================================================

ALTER TABLE utilisateur
    ADD CONSTRAINT utilisateur_role_check
        CHECK (role IN ('ROLE_CLIENT', 'ROLE_CHARGE'));

package com.bcms.entity;

/**
 * Application roles used for RBAC enforcement via Spring Security.
 * The ROLE_ prefix is required by Spring Security's default authority matching.
 *
 * Three roles (v1 with Phase 3 admin feature, D-01):
 *  - ROLE_CLIENT  — loan applicant
 *  - ROLE_CHARGE  — bank advisor (Chargé de clientèle)
 *  - ROLE_ADMIN   — administrator; added in Phase 3 by V4 migration. admin@bcms.com
 *                   is promoted to ROLE_ADMIN via V4 UPDATE and re-seeded by DataInitializer.
 *                   The utilisateur.role CHECK constraint in V4 enforces three-value
 *                   validation at the database level.
 */
public enum Role {
    ROLE_CLIENT,
    ROLE_CHARGE,
    ROLE_ADMIN
}

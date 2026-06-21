package com.bcms.entity;

/**
 * Application roles used for RBAC enforcement via Spring Security.
 * The ROLE_ prefix is required by Spring Security's default authority matching.
 *
 * Two roles only for v1 (CLAUDE.md §Constraints):
 *  - ROLE_CLIENT  — loan applicant
 *  - ROLE_CHARGE  — bank advisor (Chargé de clientèle)
 *
 * ROLE_ADMIN is intentionally excluded: no admin feature exists in the
 * v1 scope. The utilisateur.role CHECK constraint in V3 migration enforces
 * this at the database level. If admin is needed in a future phase, add it
 * here and update the CHECK constraint in a new migration at that time.
 */
public enum Role {
    ROLE_CLIENT,
    ROLE_CHARGE
}

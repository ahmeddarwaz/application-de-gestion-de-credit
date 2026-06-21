package com.bcms.entity;

/**
 * Application roles used for RBAC enforcement via Spring Security.
 * The ROLE_ prefix is required by Spring Security's default authority matching.
 */
public enum Role {
    ROLE_CLIENT,
    ROLE_CHARGE,
    ROLE_ADMIN
}

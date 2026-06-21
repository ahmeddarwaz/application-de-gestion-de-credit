package com.bcms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Immutable audit trail for all significant actions in the system.
 * Maps to the audit_log table.
 *
 * actor_id is plain BIGINT with no FK to utilisateur — this allows recording system
 * or anonymous actions where no utilisateur row exists (V1 schema decision).
 * details is JSONB — mapped as String; PostgreSQL stores it as structured JSON.
 *
 * Immutability is enforced at two levels:
 *  1. No @Setter — Lombok does not generate public setters, so no code path can
 *     mutate a persisted AuditLog through normal accessors.
 *  2. updatable = false on all audit-specific columns — Hibernate will never
 *     emit an UPDATE for these columns even if someone bypasses the accessor layer.
 *
 * Use the @Builder to construct new audit entries:
 *   AuditLog.builder().actorId(...).actionType(...).build()
 *
 * NO @Data — see CLAUDE.md.
 */
@Entity
@Table(name = "audit_log")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog extends BaseEntity {

    /** Plain BIGINT — no FK, allows system/anonymous actor entries (AUDIT-01). */
    @Column(name = "actor_id", updatable = false)
    private Long actorId;

    @Column(name = "actor_role", updatable = false)
    private String actorRole;

    @Column(name = "action_type", updatable = false)
    private String actionType;

    @Column(name = "entity_type", updatable = false)
    private String entityType;

    @Column(name = "entity_id", updatable = false)
    private Long entityId;

    /**
     * JSONB column — stored as a JSON string. Phase 7 constructs the JSON payload
     * and writes it here; PostgreSQL validates and stores it as structured JSONB.
     */
    @Column(name = "details", columnDefinition = "jsonb", updatable = false)
    private String details;
}

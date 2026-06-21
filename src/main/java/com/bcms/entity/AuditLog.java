package com.bcms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Immutable audit trail for all significant actions in the system.
 * Maps to the audit_log table.
 *
 * actor_id is plain BIGINT with no FK to utilisateur — this allows recording system
 * or anonymous actions where no utilisateur row exists (V1 schema decision).
 * details is JSONB — mapped as String; PostgreSQL stores it as structured JSON.
 * NO @Data — see CLAUDE.md.
 */
@Entity
@Table(name = "audit_log")
@Getter
@Setter
@NoArgsConstructor
public class AuditLog extends BaseEntity {

    /** Plain BIGINT — no FK, allows system/anonymous actor entries (AUDIT-01). */
    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_role")
    private String actorRole;

    @Column(name = "action_type")
    private String actionType;

    @Column(name = "entity_type")
    private String entityType;

    @Column(name = "entity_id")
    private Long entityId;

    /**
     * JSONB column — stored as a JSON string. Phase 7 constructs the JSON payload
     * and writes it here; PostgreSQL validates and stores it as structured JSONB.
     */
    @Column(name = "details", columnDefinition = "jsonb")
    private String details;
}

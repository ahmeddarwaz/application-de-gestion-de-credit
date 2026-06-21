package com.bcms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * System notification delivered to a Utilisateur (client or advisor).
 * Maps to the notification table.
 *
 * recipient_id references utilisateur(id) — use Utilisateur as the ManyToOne target
 * so both Client and ChargeClientele can receive notifications (NOTIF-01).
 * NO @Data — see CLAUDE.md.
 */
@Entity
@Table(name = "notification")
@Getter
@Setter
@NoArgsConstructor
public class Notification extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_id", nullable = false)
    private Utilisateur recipient;

    @Column(name = "message")
    private String message;

    @Column(name = "type")
    private String type;

    @Column(name = "is_read", nullable = false)
    private boolean isRead;
}

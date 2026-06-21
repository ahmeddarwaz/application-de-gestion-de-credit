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
 * Advisor comments attached to a loan request during review.
 * Maps to the commentaire table.
 *
 * NO @Data — see CLAUDE.md.
 */
@Entity
@Table(name = "commentaire")
@Getter
@Setter
@NoArgsConstructor
public class Commentaire extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "demande_credit_id", nullable = false)
    private DemandeCredit demandeCredit;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "charge_clientele_id", nullable = false)
    private ChargeClientele chargeClientele;

    @Column(name = "text")
    private String text;
}

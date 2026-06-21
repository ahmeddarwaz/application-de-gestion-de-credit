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
 * Advisor reminder linked to an overdue installment.
 * Maps to the rappel table.
 *
 * NO @Data — see CLAUDE.md.
 */
@Entity
@Table(name = "rappel")
@Getter
@Setter
@NoArgsConstructor
public class Rappel extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "echeance_id", nullable = false)
    private Echeance echeance;

    @Column(name = "note")
    private String note;

    /** Bank advisor who created the reminder (RETARD-04). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "charge_clientele_id")
    private ChargeClientele chargeClientele;
}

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

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Payment registration against an installment.
 * Maps to the paiement table.
 *
 * Financial field amount is BigDecimal — NUMERIC(15,2) (TECH-03).
 * payment_date is TIMESTAMP WITH TIME ZONE — use OffsetDateTime.
 * NO @Data — see CLAUDE.md.
 */
@Entity
@Table(name = "paiement")
@Getter
@Setter
@NoArgsConstructor
public class Paiement extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "echeance_id", nullable = false)
    private Echeance echeance;

    /** amount NUMERIC(15,2) */
    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    /** payment_date TIMESTAMP WITH TIME ZONE */
    @Column(name = "payment_date", nullable = false)
    private OffsetDateTime paymentDate;

    @Column(name = "payment_method")
    private String paymentMethod;

    /** Bank advisor who registered the payment (PAIEMENT-03). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "charge_clientele_id")
    private ChargeClientele chargeClientele;
}

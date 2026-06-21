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
 * Approved credit entity generated from a validated DemandeCredit.
 * Maps to the credit table.
 *
 * All financial fields are BigDecimal — NUMERIC(15,2) (TECH-03).
 * start_date is TIMESTAMP WITH TIME ZONE — use OffsetDateTime.
 * NO @Data — see CLAUDE.md.
 */
@Entity
@Table(name = "credit")
@Getter
@Setter
@NoArgsConstructor
public class Credit extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "demande_credit_id", nullable = false)
    private DemandeCredit demandeCredit;

    /** VARCHAR(100) snapshot of the loan type label at approval time. */
    @Column(name = "loan_type")
    private String loanType;

    /** principal_amount NUMERIC(15,2) */
    @Column(name = "principal_amount", nullable = false)
    private BigDecimal principalAmount;

    /** annual_rate NUMERIC(15,2) */
    @Column(name = "annual_rate", nullable = false)
    private BigDecimal annualRate;

    /** start_date TIMESTAMP WITH TIME ZONE */
    @Column(name = "start_date")
    private OffsetDateTime startDate;

    @Column(name = "total_installments", nullable = false)
    private Integer totalInstallments;

    /** total_cost NUMERIC(15,2) */
    @Column(name = "total_cost", nullable = false)
    private BigDecimal totalCost;
}

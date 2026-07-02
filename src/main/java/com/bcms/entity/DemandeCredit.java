package com.bcms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Loan request entity covering the full lifecycle from submission to approval/rejection.
 * Maps to the demande_credit table.
 *
 * Status managed as EnumType.STRING → VARCHAR(50) — matches schema exactly.
 * Financial field amount is BigDecimal — NUMERIC(15,2) (TECH-03).
 * NO @Data — see CLAUDE.md.
 */
@Entity
@Table(name = "demande_credit")
@Getter
@Setter
@NoArgsConstructor
public class DemandeCredit extends BaseEntity {

    /** Loan request lifecycle statuses. */
    public enum Status {
        EN_ATTENTE,
        EN_ANALYSE,
        VALIDEE,
        REFUSEE
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "loan_type_id", nullable = false)
    private LoanType loanType;

    /** amount NUMERIC(15,2) */
    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "duration_months", nullable = false)
    private Integer durationMonths;

    @Column(name = "purpose")
    private String purpose;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    /**
     * Reason provided by the advisor when a loan request is refused (REFUSEE status).
     * Nullable — only populated on rejection; null for all other statuses.
     * Maps to rejection_reason VARCHAR(2000) added by V5 migration.
     */
    @Column(name = "rejection_reason")
    private String rejectionReason;
}

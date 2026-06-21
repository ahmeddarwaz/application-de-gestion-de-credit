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
import java.time.OffsetDateTime;

/**
 * Individual installment line within a repayment schedule.
 * Maps to the echeance table.
 *
 * All financial fields are BigDecimal — NUMERIC(15,2) (TECH-03).
 * due_date is TIMESTAMP WITH TIME ZONE — use OffsetDateTime.
 * Status is EN_RETARD triggered on due date with no grace period (project decision).
 * NO @Data — see CLAUDE.md.
 */
@Entity
@Table(name = "echeance")
@Getter
@Setter
@NoArgsConstructor
public class Echeance extends BaseEntity {

    /** Installment payment statuses. */
    public enum Status {
        EN_ATTENTE,
        PAYEE,
        EN_RETARD
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "echeancier_id", nullable = false)
    private Echeancier echeancier;

    @Column(name = "sequence_number", nullable = false)
    private Integer sequenceNumber;

    /** due_date TIMESTAMP WITH TIME ZONE */
    @Column(name = "due_date", nullable = false)
    private OffsetDateTime dueDate;

    /** principal_amount NUMERIC(15,2) */
    @Column(name = "principal_amount", nullable = false)
    private BigDecimal principalAmount;

    /** interest_amount NUMERIC(15,2) */
    @Column(name = "interest_amount", nullable = false)
    private BigDecimal interestAmount;

    /** total_payment NUMERIC(15,2) */
    @Column(name = "total_payment", nullable = false)
    private BigDecimal totalPayment;

    /** remaining_balance NUMERIC(15,2) */
    @Column(name = "remaining_balance", nullable = false)
    private BigDecimal remainingBalance;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;
}

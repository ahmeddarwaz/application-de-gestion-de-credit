package com.bcms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Reference data for loan products (seeded by V2 migration).
 * Maps to the loan_type table.
 *
 * All financial fields are BigDecimal — NUMERIC(15,2) in schema (TECH-03).
 * NO @Data — see CLAUDE.md.
 */
@Entity
@Table(name = "loan_type")
@Getter
@Setter
@NoArgsConstructor
public class LoanType extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true)
    private String code;

    @Column(name = "label", nullable = false)
    private String label;

    /** default_rate NUMERIC(15,2) */
    @Column(name = "default_rate", nullable = false)
    private BigDecimal defaultRate;

    /** min_amount NUMERIC(15,2) */
    @Column(name = "min_amount", nullable = false)
    private BigDecimal minAmount;

    /** max_amount NUMERIC(15,2) */
    @Column(name = "max_amount", nullable = false)
    private BigDecimal maxAmount;

    @Column(name = "max_duration_months", nullable = false)
    private Integer maxDurationMonths;
}

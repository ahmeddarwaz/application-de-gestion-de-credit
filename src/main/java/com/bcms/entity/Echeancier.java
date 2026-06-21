package com.bcms.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Repayment schedule header — one per Credit.
 * Maps to the echeancier table (echeancier.credit_id is the FK, UNIQUE constraint enforces 1:1).
 *
 * NO @Data — see CLAUDE.md.
 */
@Entity
@Table(name = "echeancier")
@Getter
@Setter
@NoArgsConstructor
public class Echeancier extends BaseEntity {

    /**
     * Owning side of the 1:1 with Credit — echeancier.credit_id FK references credit(id).
     * UNIQUE constraint on credit_id (V1 migration) enforces one schedule per credit.
     */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "credit_id", nullable = false, unique = true)
    private Credit credit;

    /** Installment lines generated for this schedule. */
    @OneToMany(mappedBy = "echeancier")
    private List<Echeance> echeances = new ArrayList<>();
}

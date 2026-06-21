package com.bcms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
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
 * Client sub-entity joined to utilisateur via JOINED inheritance.
 * Maps to the client table (columns: cin, full_name, date_of_birth, address,
 * phone, monthly_income, employer, employment_type, charge_clientele_id).
 *
 * NO @Data — see CLAUDE.md. Financial field monthlyIncome is BigDecimal (TECH-03).
 * All imports are jakarta.* (never javax.*).
 */
@Entity
@Table(name = "client")
@DiscriminatorValue("CLIENT")
@Getter
@Setter
@NoArgsConstructor
public class Client extends Utilisateur {

    @Column(name = "cin")
    private String cin;

    @Column(name = "full_name")
    private String fullName;

    /** date_of_birth is TIMESTAMP WITH TIME ZONE in V1 schema — use OffsetDateTime. */
    @Column(name = "date_of_birth")
    private OffsetDateTime dateOfBirth;

    @Column(name = "address")
    private String address;

    @Column(name = "phone")
    private String phone;

    /** NUMERIC(15,2) financial field — BigDecimal mandatory (TECH-03). */
    @Column(name = "monthly_income")
    private BigDecimal monthlyIncome;

    @Column(name = "employer")
    private String employer;

    @Column(name = "employment_type")
    private String employmentType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "charge_clientele_id")
    private ChargeClientele chargeClientele;
}

package com.bcms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * ChargeClientele (Bank Advisor) sub-entity joined to utilisateur via JOINED inheritance.
 * Maps to the charge_clientele table (columns: matricule, department).
 *
 * NO @Data — see CLAUDE.md. Inverse side of the Client ManyToOne relationship.
 * All imports are jakarta.* (never javax.*).
 */
@Entity
@Table(name = "charge_clientele")
@DiscriminatorValue("CHARGE")
@Getter
@Setter
@NoArgsConstructor
public class ChargeClientele extends Utilisateur {

    @Column(name = "matricule")
    private String matricule;

    @Column(name = "department")
    private String department;

    /** Inverse side of Client#chargeClientele — not owning, no JOIN column here. */
    @OneToMany(mappedBy = "chargeClientele")
    private List<Client> clients = new ArrayList<>();
}

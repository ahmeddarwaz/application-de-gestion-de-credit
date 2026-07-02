package com.bcms.repayment;

import com.bcms.entity.Echeancier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for Echeancier entity.
 *
 * The UNIQUE constraint on echeancier.credit_id (V1 migration) guarantees at most
 * one schedule per credit; findByCreditId returns Optional to represent this 0-or-1
 * cardinality without requiring a findOne / getOne call.
 *
 * All imports are Spring / jakarta namespaces (never javax.*).
 */
@Repository
public interface EcheancierRepository extends JpaRepository<Echeancier, Long> {

    /**
     * Look up the repayment schedule header for a given credit.
     *
     * @param creditId the Credit entity ID
     * @return Optional<Echeancier> — empty if no schedule generated yet for this credit
     */
    Optional<Echeancier> findByCreditId(Long creditId);
}

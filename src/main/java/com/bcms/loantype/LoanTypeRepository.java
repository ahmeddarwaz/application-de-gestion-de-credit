package com.bcms.loantype;

import com.bcms.entity.LoanType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for LoanType reference data.
 *
 * LoanType is seeded read-only reference data (V2 migration) — no write methods
 * are needed beyond what JpaRepository provides.
 *
 * findAll() is the primary operation for GET /api/v1/loan-types (D-04).
 * findByCode(String) is provided for SimulationService lookups (D-02) if needed.
 *
 * All imports are Spring namespaces only (never javax.*).
 */
@Repository
public interface LoanTypeRepository extends JpaRepository<LoanType, Long> {

    /**
     * Lookup a loan type by its code (e.g., "PRET_PERSONNEL").
     * Used by SimulationService for bounds validation (D-02) if lookup-by-code is preferred.
     */
    Optional<LoanType> findByCode(String code);
}

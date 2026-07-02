package com.bcms.repayment;

import com.bcms.entity.Credit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for Credit entity — repayment domain.
 *
 * All queries are advisor-scoped or client-scoped to prevent cross-portfolio
 * reads at the repository layer (T-05-01, mirroring the T-03-04 pattern).
 *
 * CLIENT queries: scope to credit.demandeCredit.client.id = :clientId.
 * ADVISOR queries: scope via the join path
 *   credit.demandeCredit.client.chargeClientele.id = :advisorId.
 *
 * All @Query named parameters carry @Param — required by Hibernate 6 (Pitfall 6).
 * All imports are Spring / jakarta namespaces (never javax.*).
 */
@Repository
public interface CreditRepository extends JpaRepository<Credit, Long> {

    // ─── CLIENT QUERIES ───────────────────────────────────────────────────────

    /**
     * All credits belonging to a given client.
     * Used by client-facing credit list endpoint (ECHEANCIER-01).
     */
    List<Credit> findByDemandeCreditClientId(Long clientId);

    /**
     * Ownership-scoped single credit lookup for CLIENT role.
     * Returns empty if the credit exists but does NOT belong to clientId —
     * returns 404 instead of 403, hiding credit existence (security-conservative).
     */
    Optional<Credit> findByIdAndDemandeCreditClientId(Long id, Long clientId);

    // ─── ADVISOR QUERIES ──────────────────────────────────────────────────────

    /**
     * All credits within the advisor's portfolio, ordered by start_date DESC.
     * Join path: Credit → demandeCredit → client → chargeClientele → id.
     *
     * @param advisorId the authenticated advisor's ID
     * @return list of Credit entities scoped to the advisor's clients
     */
    @Query("""
            SELECT c FROM Credit c
            WHERE c.demandeCredit.client.chargeClientele.id = :advisorId
            ORDER BY c.startDate DESC
            """)
    List<Credit> findByAdvisorId(@Param("advisorId") Long advisorId);

    /**
     * Advisor-scoped single credit lookup.
     * Returns empty if the credit exists but belongs to a different advisor's client —
     * 404 response hides credit existence from unauthorized advisors.
     *
     * @param id         the credit ID to fetch
     * @param advisorId  the authenticated advisor's ID
     * @return Optional<Credit> scoped to the advisor's portfolio
     */
    @Query("""
            SELECT c FROM Credit c
            WHERE c.id = :id
              AND c.demandeCredit.client.chargeClientele.id = :advisorId
            """)
    Optional<Credit> findByIdAndAdvisorId(@Param("id") Long id,
                                           @Param("advisorId") Long advisorId);
}

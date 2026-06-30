package com.bcms.credit;

import com.bcms.entity.DemandeCredit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for DemandeCredit entity.
 *
 * CLIENT queries scope results to the authenticated client's own requests.
 * ADVISOR queries scope results to the advisor's assigned clients' requests via
 * the join path: DemandeCredit → client → chargeClientele.id = :advisorId.
 *
 * All @Query named parameters carry @Param — required by Hibernate 6 for named
 * parameter binding in JPQL (RESEARCH Pitfall 6).
 *
 * countQuery added explicitly to avoid ORDER BY in Hibernate-generated count sub-query
 * (RESEARCH Pitfall 6 / Pattern 2). The countQuery uses the same WHERE clause but
 * omits ORDER BY (ORDER BY is meaningless for COUNT).
 *
 * All imports are Spring / jakarta namespaces (never javax.*).
 */
@Repository
public interface DemandeCreditRepository extends JpaRepository<DemandeCredit, Long> {

    // ─── CLIENT QUERIES ───────────────────────────────────────────────────────

    /**
     * All requests submitted by a given client (DEMANDE-03).
     * Used by DemandeCreditService.listOwnRequests().
     */
    List<DemandeCredit> findByClientId(Long clientId);

    /**
     * Ownership-scoped single-request lookup (DEMANDE-04, T-04-04).
     *
     * Returns empty if the request exists but does NOT belong to clientId —
     * causes 404 instead of 403, hiding request existence (security-conservative).
     * Also used by Plan 03 DocumentService.upload() to verify client ownership
     * before accepting a file upload.
     */
    Optional<DemandeCredit> findByIdAndClientId(Long id, Long clientId);

    // ─── ADVISOR QUERIES ──────────────────────────────────────────────────────

    /**
     * Paginated, filterable list of requests belonging to the advisor's assigned clients
     * (DEMANDE-05, T-04-05).
     *
     * Filter dimensions (all nullable — null means "no filter on this dimension"):
     *  - advisorId  : required; scopes to the advisor's portfolio via the join path
     *  - status     : optional; exact enum match on d.status
     *  - clientId   : optional; exact numeric match per D-07
     *  - fromDate   : optional; d.createdAt >= :fromDate (OffsetDateTime midnight UTC)
     *  - toDate     : optional; d.createdAt <= :toDate (next day midnight UTC, from controller)
     *
     * Join path explanation:
     *   d.client.chargeClientele.id = :advisorId
     *   DemandeCredit → client (ManyToOne LAZY) → chargeClientele (ManyToOne LAZY) → id
     *
     * JPQL null-idiom: (:param IS NULL OR d.field = :param)
     *   When :param is null, PostgreSQL evaluates (null IS NULL) = TRUE → condition vacuously satisfied.
     *
     * Explicit countQuery attribute prevents Hibernate 6 from wrapping the ORDER BY
     * sub-query in a naive COUNT — which can fail in some Hibernate versions (Pitfall 6).
     *
     * @param advisorId the authenticated advisor's ID (from @AuthenticationPrincipal)
     * @param status    optional status filter; null = all statuses
     * @param clientId  optional client filter; null = all assigned clients
     * @param fromDate  optional lower bound on createdAt (inclusive); null = no lower bound
     * @param toDate    optional upper bound on createdAt (exclusive, controller adds 1 day); null = no upper bound
     * @param pageable  pagination parameters (page, size, sort)
     * @return page of DemandeCredit scoped to the advisor's portfolio
     */
    @Query(
        value = """
            SELECT d FROM DemandeCredit d
            WHERE d.client.chargeClientele.id = :advisorId
              AND (:status IS NULL OR d.status = :status)
              AND (:clientId IS NULL OR d.client.id = :clientId)
              AND (:fromDate IS NULL OR d.createdAt >= :fromDate)
              AND (:toDate IS NULL OR d.createdAt <= :toDate)
            ORDER BY d.createdAt DESC
            """,
        countQuery = """
            SELECT COUNT(d) FROM DemandeCredit d
            WHERE d.client.chargeClientele.id = :advisorId
              AND (:status IS NULL OR d.status = :status)
              AND (:clientId IS NULL OR d.client.id = :clientId)
              AND (:fromDate IS NULL OR d.createdAt >= :fromDate)
              AND (:toDate IS NULL OR d.createdAt <= :toDate)
            """
    )
    Page<DemandeCredit> findByAdvisorFiltered(
            @Param("advisorId") Long advisorId,
            @Param("status")    DemandeCredit.Status status,
            @Param("clientId")  Long clientId,
            @Param("fromDate")  OffsetDateTime fromDate,
            @Param("toDate")    OffsetDateTime toDate,
            Pageable pageable);
}

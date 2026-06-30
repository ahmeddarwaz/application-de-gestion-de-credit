package com.bcms.credit;

import com.bcms.entity.Commentaire;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for Commentaire entity.
 *
 * save(Commentaire) from JpaRepository is sufficient for Phase 4:
 * advisors can add comments to loan requests (DEMANDE-08 / D-10).
 *
 * Phase 7 may add findByDemandeCreditId() and related queries for
 * comment listing endpoints.
 *
 * All imports are Spring namespaces only (never javax.*).
 */
@Repository
public interface CommentaireRepository extends JpaRepository<Commentaire, Long> {
    // save(Commentaire) from JpaRepository is sufficient for Phase 4.
    // Phase 7 will add query methods for comment listing.
}

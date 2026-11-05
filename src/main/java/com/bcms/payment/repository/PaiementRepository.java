package com.bcms.payment.repository;

import com.bcms.entity.Paiement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PaiementRepository extends JpaRepository<Paiement, Long> {

    @Query(
        value = """
            SELECT p FROM Paiement p
            WHERE p.echeance.echeancier.credit.demandeCredit.client.id = :clientId
            ORDER BY p.paymentDate DESC
            """,
        countQuery = """
            SELECT COUNT(p) FROM Paiement p
            WHERE p.echeance.echeancier.credit.demandeCredit.client.id = :clientId
            """
    )
    Page<Paiement> findByClientId(@Param("clientId") Long clientId, Pageable pageable);

    Optional<Paiement> findByEcheanceId(Long echeanceId);
}

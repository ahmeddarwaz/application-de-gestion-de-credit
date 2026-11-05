package com.bcms.repayment;

import com.bcms.entity.Echeance;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Spring Data JPA repository for Echeance entity.
 */
@Repository
public interface EcheanceRepository extends JpaRepository<Echeance, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT e FROM Echeance e
            WHERE e.id = :id
              AND e.echeancier.credit.demandeCredit.client.chargeClientele.id = :advisorId
            """)
    Optional<Echeance> findByIdAndAdvisorIdWithLock(@Param("id") Long id, @Param("advisorId") Long advisorId);

    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE Echeance e
            SET e.status = com.bcms.entity.Echeance.Status.EN_RETARD,
                e.updatedAt = :now
            WHERE e.status = com.bcms.entity.Echeance.Status.EN_ATTENTE
              AND e.dueDate <= :cutoffDate
            """)
    int markOverdueInstallments(@Param("cutoffDate") OffsetDateTime cutoffDate,
                                @Param("now") OffsetDateTime now);
}

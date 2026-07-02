package com.bcms.repayment;

import com.bcms.entity.Echeance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for Echeance entity.
 *
 * Only inherited JpaRepository methods are needed in this plan:
 *  - saveAll(List<Echeance>) — called by RepaymentScheduleService after saving the parent Echeancier
 *    to ensure the FK echeancier_id is non-null on every installment row (KEY_LINK: FK ordering).
 *
 * Additional query methods (e.g., findByEcheancierCreditId, findByStatus) will be added in Plans 02/03
 * when the payment and overdue-detection workflows are implemented.
 *
 * All imports are Spring / jakarta namespaces (never javax.*).
 */
@Repository
public interface EcheanceRepository extends JpaRepository<Echeance, Long> {
    // Inherited saveAll is the only method needed at this stage.
    // Plan 02 and Plan 03 will extend this interface with finder methods.
}

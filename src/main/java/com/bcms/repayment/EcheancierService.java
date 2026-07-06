package com.bcms.repayment;

import com.bcms.entity.Credit;
import com.bcms.entity.Echeancier;
import com.bcms.exception.ResourceNotFoundException;
import com.bcms.repayment.dto.EcheancierResponse;
import com.bcms.repayment.mapper.EcheancierMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only service for the full repayment schedule view model (ECHEANCIER-04, ECHEANCIER-05).
 *
 * Security model (mirrors T-05-08 / T-05-09):
 *  - getOwnSchedule scopes the credit lookup to the authenticated client via
 *    CreditRepository.findByIdAndDemandeCreditClientId BEFORE loading the schedule.
 *    A credit not owned by the client returns 404 (not 403) to hide existence (ECHEANCIER-04).
 *  - getAdvisorSchedule scopes the credit lookup to the advisor's portfolio via
 *    CreditRepository.findByIdAndAdvisorId BEFORE loading the schedule.
 *    An out-of-portfolio credit returns 404 (ECHEANCIER-05).
 *
 * Transaction strategy (OSIV OFF — spring.jpa.open-in-view=false):
 *  - Both methods @Transactional(readOnly = true) so EcheancierMapper can safely
 *    resolve the LAZY Echeancier.echeances collection (and Echeancier.credit)
 *    before the transaction closes.
 *
 * Constructor injection only — no @Autowired field injection (CLAUDE.md).
 */
@Service
public class EcheancierService {

    private final CreditRepository creditRepository;
    private final EcheancierRepository echeancierRepository;
    private final EcheancierMapper echeancierMapper;

    public EcheancierService(CreditRepository creditRepository,
                              EcheancierRepository echeancierRepository,
                              EcheancierMapper echeancierMapper) {
        this.creditRepository = creditRepository;
        this.echeancierRepository = echeancierRepository;
        this.echeancierMapper = echeancierMapper;
    }

    /**
     * Return the full repayment schedule for a credit owned by the given client (ECHEANCIER-04).
     *
     * The credit ownership check runs first via findByIdAndDemandeCreditClientId; only
     * then is the schedule loaded and mapped.
     *
     * @param clientId the authenticated client's ID
     * @param creditId the credit ID (untrusted path parameter)
     * @return full EcheancierResponse with all installment lines
     * @throws ResourceNotFoundException if the credit does not exist, belongs to another
     *                                    client, or has no generated schedule
     */
    @Transactional(readOnly = true)
    public EcheancierResponse getOwnSchedule(Long clientId, Long creditId) {
        Credit credit = creditRepository.findByIdAndDemandeCreditClientId(creditId, clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Credit not found: " + creditId));

        Echeancier echeancier = echeancierRepository.findByCreditId(credit.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Schedule not found for credit: " + creditId));

        return echeancierMapper.toResponse(echeancier);
    }

    /**
     * Return the full repayment schedule for a credit in the advisor's portfolio (ECHEANCIER-05).
     *
     * The portfolio scope check runs first via findByIdAndAdvisorId; only then is the
     * schedule loaded and mapped.
     *
     * @param advisorId the authenticated advisor's ID
     * @param creditId  the credit ID (untrusted path parameter)
     * @return full EcheancierResponse with all installment lines
     * @throws ResourceNotFoundException if the credit does not exist, is out of the
     *                                    advisor's portfolio, or has no generated schedule
     */
    @Transactional(readOnly = true)
    public EcheancierResponse getAdvisorSchedule(Long advisorId, Long creditId) {
        Credit credit = creditRepository.findByIdAndAdvisorId(creditId, advisorId)
                .orElseThrow(() -> new ResourceNotFoundException("Credit not found: " + creditId));

        Echeancier echeancier = echeancierRepository.findByCreditId(credit.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Schedule not found for credit: " + creditId));

        return echeancierMapper.toResponse(echeancier);
    }
}

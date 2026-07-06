package com.bcms.repayment;

import com.bcms.entity.Credit;
import com.bcms.exception.ResourceNotFoundException;
import com.bcms.repayment.dto.CreditResponse;
import com.bcms.repayment.dto.CreditSummaryResponse;
import com.bcms.repayment.mapper.CreditMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Read-only service for the approved-credit view model (ECHEANCIER-04, ECHEANCIER-05).
 *
 * Security model (mirrors T-03-04 / T-04-04 patterns):
 *  - Client methods scope results to the authenticated client's own credits via
 *    findByDemandeCreditClientId / findByIdAndDemandeCreditClientId. Non-owned
 *    credits return 404 (not 403) to hide existence (T-05-08).
 *  - Advisor methods scope results to credits in the advisor's portfolio via
 *    findByAdvisorId / findByIdAndAdvisorId (join path through demandeCredit.client.chargeClientele).
 *    Out-of-portfolio credits return 404 (T-05-09).
 *
 * Transaction strategy (OSIV OFF — spring.jpa.open-in-view=false):
 *  - All methods @Transactional(readOnly = true) so CreditMapper can safely resolve
 *    the LAZY Credit.demandeCredit association (and its nested client) before the
 *    transaction closes.
 *
 * Constructor injection only — no @Autowired field injection (CLAUDE.md).
 */
@Service
public class CreditService {

    private final CreditRepository creditRepository;
    private final CreditMapper creditMapper;

    public CreditService(CreditRepository creditRepository, CreditMapper creditMapper) {
        this.creditRepository = creditRepository;
        this.creditMapper = creditMapper;
    }

    /**
     * List all credits belonging to the authenticated client (ECHEANCIER-04).
     *
     * @param clientId the authenticated client's ID
     * @return list of CreditSummaryResponse for all the client's credits
     */
    @Transactional(readOnly = true)
    public List<CreditSummaryResponse> listByClient(Long clientId) {
        return creditRepository.findByDemandeCreditClientId(clientId)
                .stream()
                .map(creditMapper::toSummary)
                .collect(Collectors.toList());
    }

    /**
     * Return the full detail of a specific credit owned by the given client (ECHEANCIER-04).
     *
     * Ownership is enforced at the repository level via findByIdAndDemandeCreditClientId:
     * a credit belonging to another client returns empty -> 404 (not 403).
     *
     * @param clientId the authenticated client's ID
     * @param creditId the credit ID (untrusted path parameter)
     * @return full CreditResponse for the owned credit
     * @throws ResourceNotFoundException if the credit does not exist OR belongs to another client
     */
    @Transactional(readOnly = true)
    public CreditResponse getByClient(Long clientId, Long creditId) {
        Credit credit = creditRepository.findByIdAndDemandeCreditClientId(creditId, clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Credit not found: " + creditId));
        return creditMapper.toResponse(credit);
    }

    /**
     * List all credits within the advisor's portfolio (ECHEANCIER-05).
     *
     * @param advisorId the authenticated advisor's ID
     * @return list of CreditSummaryResponse scoped to the advisor's clients
     */
    @Transactional(readOnly = true)
    public List<CreditSummaryResponse> listByAdvisor(Long advisorId) {
        return creditRepository.findByAdvisorId(advisorId)
                .stream()
                .map(creditMapper::toSummary)
                .collect(Collectors.toList());
    }

    /**
     * Return the full detail of a specific credit within the advisor's portfolio (ECHEANCIER-05).
     *
     * Scope is enforced at the repository level via findByIdAndAdvisorId:
     * an out-of-portfolio credit returns empty -> 404 (not 403).
     *
     * @param advisorId the authenticated advisor's ID
     * @param creditId  the credit ID (untrusted path parameter)
     * @return full CreditResponse for the scoped credit
     * @throws ResourceNotFoundException if the credit does not exist OR is out of the advisor's portfolio
     */
    @Transactional(readOnly = true)
    public CreditResponse getByAdvisor(Long advisorId, Long creditId) {
        Credit credit = creditRepository.findByIdAndAdvisorId(creditId, advisorId)
                .orElseThrow(() -> new ResourceNotFoundException("Credit not found: " + creditId));
        return creditMapper.toResponse(credit);
    }
}

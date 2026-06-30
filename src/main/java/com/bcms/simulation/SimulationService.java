package com.bcms.simulation;

import com.bcms.entity.LoanType;
import com.bcms.exception.ResourceNotFoundException;
import com.bcms.exception.UnprocessableEntityException;
import com.bcms.loantype.LoanTypeRepository;
import com.bcms.simulation.dto.SimulationInstallmentResponse;
import com.bcms.simulation.dto.SimulationRequest;
import com.bcms.simulation.dto.SimulationResponse;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Stateless service that computes a capital-constant loan repayment schedule preview (SIM-01, SIM-02, SIM-03).
 *
 * Design invariants:
 *  - D-03: NO write repository dependency — no entity is persisted (stateless by design).
 *    The constructor takes ONLY LoanTypeRepository (needed for bounds validation D-02).
 *  - D-02: Server validates amount within LoanType.minAmount..maxAmount and
 *    durationMonths <= LoanType.maxDurationMonths before any computation.
 *    Violations → UnprocessableEntityException (422, T-04-01, T-04-02).
 *  - Capital constant math: fixed principal per period (amount / N), decreasing interest
 *    as remaining balance shrinks. Last installment absorbs cumulative rounding so the
 *    sum of all principals equals the requested amount exactly (SIM-02, ECHEANCIER-03).
 *  - No double or float anywhere — BigDecimal with RoundingMode.HALF_UP throughout (TECH-03).
 *
 * Constructor injection only. No @Transactional needed — no DB writes; the single findById
 * read is safe without a transaction since LoanType has no LAZY associations.
 *
 * All imports are Spring/jakarta namespaces (never javax.*).
 */
@Service
public class SimulationService {

    private final LoanTypeRepository loanTypeRepository;

    public SimulationService(LoanTypeRepository loanTypeRepository) {
        this.loanTypeRepository = loanTypeRepository;
    }

    /**
     * Compute and return a complete capital-constant repayment schedule (SIM-01, SIM-02, SIM-03).
     *
     * Steps:
     *  1. Load LoanType — 404 if not found.
     *  2. Validate amount bounds and duration cap (D-02) — 422 on violation.
     *  3. Compute fixed monthly rate and fixed principal (BigDecimal, HALF_UP).
     *  4. Loop N periods: compute interest on remaining balance; last period absorbs rounding.
     *  5. Wrap in SimulationResponse and return — nothing persisted.
     *
     * @param req validated SimulationRequest (amount, durationMonths, annualRate, loanTypeId)
     * @return SimulationResponse with N-entry schedule plus echoed request fields
     * @throws ResourceNotFoundException     if loanTypeId is not found (404)
     * @throws UnprocessableEntityException  if amount or durationMonths violate LoanType bounds (422)
     */
    public SimulationResponse simulate(SimulationRequest req) {

        // Step 1: load LoanType — throws 404 if not found
        LoanType loanType = loanTypeRepository.findById(req.getLoanTypeId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Loan type not found: " + req.getLoanTypeId()));

        // Step 2: bounds validation (D-02) — runs BEFORE computation (T-04-02: no DoS)
        validateBounds(req, loanType);

        // Step 3: derive fixed per-period values
        BigDecimal amount       = req.getAmount();
        int        N            = req.getDurationMonths();
        BigDecimal annualRate   = req.getAnnualRate();

        // Monthly rate at high precision (10 dp) to avoid compound rounding errors
        // annualRate / 1200 — not annualRate / 12 / 100 in two steps (RESEARCH Pattern 1)
        BigDecimal monthlyRate = annualRate.divide(
                BigDecimal.valueOf(1200), 10, RoundingMode.HALF_UP);

        // Fixed principal per period (rounded to 2 dp, HALF_UP)
        BigDecimal fixedPrincipal = amount.divide(
                BigDecimal.valueOf(N), 2, RoundingMode.HALF_UP);

        // Step 4: capital-constant loop
        List<SimulationInstallmentResponse> schedule = new ArrayList<>(N);
        BigDecimal remainingBalance    = amount;
        BigDecimal cumulativePrincipal = BigDecimal.ZERO;
        LocalDate  baseDate            = LocalDate.now();

        for (int k = 1; k <= N; k++) {
            // Last installment absorbs cumulative rounding so sum(principals) == amount exactly
            BigDecimal principal;
            if (k == N) {
                principal = amount.subtract(cumulativePrincipal);
            } else {
                principal = fixedPrincipal;
                cumulativePrincipal = cumulativePrincipal.add(fixedPrincipal);
            }

            BigDecimal interest = remainingBalance
                    .multiply(monthlyRate)
                    .setScale(2, RoundingMode.HALF_UP);

            BigDecimal totalPayment    = principal.add(interest);
            remainingBalance           = remainingBalance.subtract(principal);

            schedule.add(SimulationInstallmentResponse.builder()
                    .installmentNumber(k)
                    .dueDate(baseDate.plusMonths(k))
                    .principal(principal)
                    .interest(interest)
                    .totalPayment(totalPayment)
                    .remainingBalance(remainingBalance.max(BigDecimal.ZERO)) // guard against -0.00
                    .build());
        }

        // Step 5: wrap and return — nothing persisted (D-03)
        return SimulationResponse.builder()
                .schedule(schedule)
                .loanTypeId(req.getLoanTypeId())
                .amount(req.getAmount())
                .durationMonths(req.getDurationMonths())
                .annualRate(req.getAnnualRate())
                .build();
    }

    /**
     * Validate simulation parameters against LoanType bounds (D-02, T-04-01, T-04-02).
     *
     * Runs BEFORE the computation loop to prevent DoS via a huge N loop (T-04-02).
     * Uses BigDecimal.compareTo() — never .equals() for financial comparisons.
     *
     * @throws UnprocessableEntityException if any bound is violated (HTTP 422)
     */
    private void validateBounds(SimulationRequest req, LoanType loanType) {
        BigDecimal amount = req.getAmount();

        // amount must be >= minAmount
        if (amount.compareTo(loanType.getMinAmount()) < 0) {
            throw new UnprocessableEntityException(String.format(
                    "Amount %.2f is below the minimum %.2f for loan type '%s'",
                    amount, loanType.getMinAmount(), loanType.getCode()));
        }

        // amount must be <= maxAmount
        if (amount.compareTo(loanType.getMaxAmount()) > 0) {
            throw new UnprocessableEntityException(String.format(
                    "Amount %.2f exceeds the maximum %.2f for loan type '%s'",
                    amount, loanType.getMaxAmount(), loanType.getCode()));
        }

        // durationMonths must be <= maxDurationMonths
        if (req.getDurationMonths() > loanType.getMaxDurationMonths()) {
            throw new UnprocessableEntityException(String.format(
                    "Duration %d months exceeds the maximum %d for loan type '%s'",
                    req.getDurationMonths(), loanType.getMaxDurationMonths(), loanType.getCode()));
        }
    }
}

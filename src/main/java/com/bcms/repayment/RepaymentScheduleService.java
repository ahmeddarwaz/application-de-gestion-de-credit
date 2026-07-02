package com.bcms.repayment;

import com.bcms.entity.Credit;
import com.bcms.entity.Echeance;
import com.bcms.entity.Echeancier;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates and persists a capital-constant repayment schedule for an approved Credit.
 *
 * Design invariants:
 *  - No @Transactional on generate() — runs inside the caller's transaction via REQUIRED
 *    propagation (ApprovalService wraps the full approve-create-generate flow in one TX).
 *  - echeancierRepository.save() is called BEFORE echeanceRepository.saveAll() so that
 *    the echeancier_id FK is non-null on every Echeance row (RESEARCH Pitfall 2).
 *  - Capital-constant math: fixed principal per period (principalAmount / N), decreasing
 *    interest as the remaining balance shrinks. The last installment absorbs cumulative
 *    rounding so the sum of all principals equals principalAmount exactly (ECHEANCIER-03).
 *  - monthlyRate = annualRate / 1200 computed in a single divide at 10 decimal places —
 *    no two-step / 12 / 100 chain that would compound rounding (RESEARCH Pattern 1).
 *  - No double or float anywhere — BigDecimal with RoundingMode.HALF_UP throughout (TECH-03).
 *
 * Constructor injection only. All imports are Spring / jakarta namespaces (never javax.*).
 */
@Service
public class RepaymentScheduleService {

    private final EcheancierRepository echeancierRepository;
    private final EcheanceRepository   echeanceRepository;

    public RepaymentScheduleService(EcheancierRepository echeancierRepository,
                                    EcheanceRepository echeanceRepository) {
        this.echeancierRepository = echeancierRepository;
        this.echeanceRepository   = echeanceRepository;
    }

    /**
     * Generate and persist a capital-constant repayment schedule for the given Credit.
     *
     * Steps:
     *  1. Instantiate and save Echeancier FIRST (FK ordering — RESEARCH Pitfall 2).
     *  2. Loop N periods: compute interest on remaining balance; last period absorbs rounding.
     *  3. saveAll(echeances) — echeancier is already persisted so FK is non-null.
     *  4. Return totalCost (sum of all totalPayment values) to the caller for persistence.
     *
     * Called by ApprovalService inside an existing @Transactional context (REQUIRED propagation).
     * Do NOT add @Transactional to this method (Plans 02 spec).
     *
     * @param credit the persisted Credit entity with non-null principalAmount, annualRate,
     *               totalInstallments, and startDate
     * @return total cost of the loan (sum of all installment totalPayment values)
     */
    public BigDecimal generate(Credit credit) {

        BigDecimal amount     = credit.getPrincipalAmount();
        int        N          = credit.getTotalInstallments();
        BigDecimal annualRate = credit.getAnnualRate();

        // Monthly rate at high precision (10 dp) — single-step to avoid compound rounding
        // annualRate / 1200, not annualRate / 12 / 100 (RESEARCH Pattern 1)
        BigDecimal monthlyRate = annualRate.divide(
                BigDecimal.valueOf(1200), 10, RoundingMode.HALF_UP);

        // Fixed principal per period (rounded to 2 dp, HALF_UP)
        BigDecimal fixedPrincipal = amount.divide(
                BigDecimal.valueOf(N), 2, RoundingMode.HALF_UP);

        // Step 1: persist Echeancier BEFORE Echeance rows so FK is non-null (KEY_LINK)
        Echeancier echeancier = new Echeancier();
        echeancier.setCredit(credit);
        echeancierRepository.save(echeancier);

        // Step 2: capital-constant loop
        List<Echeance> echeances         = new ArrayList<>(N);
        BigDecimal     remainingBalance   = amount;
        BigDecimal     cumulativePrincipal = BigDecimal.ZERO;
        BigDecimal     totalCost          = BigDecimal.ZERO;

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

            BigDecimal totalPayment = principal.add(interest);
            remainingBalance        = remainingBalance.subtract(principal);

            Echeance echeance = new Echeance();
            echeance.setEcheancier(echeancier);
            echeance.setSequenceNumber(k);
            echeance.setDueDate(credit.getStartDate().plusMonths(k));
            echeance.setPrincipalAmount(principal);
            echeance.setInterestAmount(interest);
            echeance.setTotalPayment(totalPayment);
            echeance.setRemainingBalance(remainingBalance.max(BigDecimal.ZERO)); // guard -0.00
            echeance.setStatus(Echeance.Status.EN_ATTENTE);

            echeances.add(echeance);
            totalCost = totalCost.add(totalPayment);
        }

        // Step 3: persist all installment rows — echeancier already saved above (FK non-null)
        echeanceRepository.saveAll(echeances);

        return totalCost;
    }
}

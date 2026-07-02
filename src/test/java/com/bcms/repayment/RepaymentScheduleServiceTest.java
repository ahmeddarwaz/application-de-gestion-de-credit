package com.bcms.repayment;

import com.bcms.entity.Credit;
import com.bcms.entity.Echeance;
import com.bcms.entity.Echeancier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

/**
 * Unit tests for RepaymentScheduleService — ECHEANCIER-01, ECHEANCIER-02, ECHEANCIER-03.
 *
 * No Spring context — pure Mockito unit test.
 * Covers all behaviors mandated by the plan:
 *  1. Sum of all Echeance.principalAmount equals credit.principalAmount exactly (ECHEANCIER-03)
 *  2. generate returns exactly N installment rows (ECHEANCIER-01)
 *  3. N=1 boundary: single installment principal equals full loan amount
 *  4. Each Echeance has non-null sequenceNumber, dueDate, and status EN_ATTENTE (ECHEANCIER-02)
 *  5. echeancierRepository.save is called BEFORE echeanceRepository.saveAll (FK ordering)
 *
 * Threat coverage:
 *  T-05-01: principal/interest math server-derived from Credit; BigDecimal HALF_UP
 *  Last-installment absorption asserted by sum-of-principals test (compareTo == 0)
 */
@ExtendWith(MockitoExtension.class)
class RepaymentScheduleServiceTest {

    @Mock
    private EcheancierRepository echeancierRepository;

    @Mock
    private EcheanceRepository echeanceRepository;

    @InjectMocks
    private RepaymentScheduleService repaymentScheduleService;

    // ── Helper ────────────────────────────────────────────────────────────────

    /**
     * Build a Credit for testing with the given financial parameters.
     * Sets a non-null startDate (OffsetDateTime.now(ZoneOffset.UTC)) so the
     * dueDate computation startDate.plusMonths(k) does not NPE.
     */
    private Credit buildCredit(BigDecimal amount, int months, BigDecimal annualRate) {
        Credit credit = new Credit();
        credit.setPrincipalAmount(amount);
        credit.setTotalInstallments(months);
        credit.setAnnualRate(annualRate);
        credit.setStartDate(OffsetDateTime.now(ZoneOffset.UTC));
        return credit;
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 1: sum of all principalAmounts equals the loan amount exactly (ECHEANCIER-03)
    // ────────────────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    @Test
    void generate_sumOfPrincipals_equalsLoanAmount() {
        // Arrange
        BigDecimal amount = new BigDecimal("12000.00");
        Credit credit = buildCredit(amount, 12, new BigDecimal("6.00"));

        when(echeancierRepository.save(any(Echeancier.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        ArgumentCaptor<List<Echeance>> captor = ArgumentCaptor.forClass(List.class);
        when(echeanceRepository.saveAll(captor.capture()))
                .thenAnswer(inv -> inv.getArgument(0));

        // Act
        BigDecimal totalCost = repaymentScheduleService.generate(credit);

        // Assert — last-installment absorption must make sum exactly equal to amount
        List<Echeance> saved = captor.getValue();
        BigDecimal sumPrincipals = saved.stream()
                .map(Echeance::getPrincipalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sumPrincipals.compareTo(amount)).isZero();
        assertThat(totalCost).isNotNull();
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 2: generate returns exactly N installment rows (ECHEANCIER-01)
    // ────────────────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    @Test
    void generate_returnsNInstallments() {
        // Arrange
        Credit credit = buildCredit(new BigDecimal("12000.00"), 12, new BigDecimal("6.00"));

        when(echeancierRepository.save(any(Echeancier.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        ArgumentCaptor<List<Echeance>> captor = ArgumentCaptor.forClass(List.class);
        when(echeanceRepository.saveAll(captor.capture()))
                .thenAnswer(inv -> inv.getArgument(0));

        // Act
        repaymentScheduleService.generate(credit);

        // Assert
        assertThat(captor.getValue()).hasSize(12);
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 3: N=1 boundary — single installment principal equals full amount
    // ────────────────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    @Test
    void generate_singleInstallment_equalsFullAmount() {
        // Arrange
        BigDecimal amount = new BigDecimal("5000.00");
        Credit credit = buildCredit(amount, 1, new BigDecimal("5.00"));

        when(echeancierRepository.save(any(Echeancier.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        ArgumentCaptor<List<Echeance>> captor = ArgumentCaptor.forClass(List.class);
        when(echeanceRepository.saveAll(captor.capture()))
                .thenAnswer(inv -> inv.getArgument(0));

        // Act
        repaymentScheduleService.generate(credit);

        // Assert — single installment; last-installment absorption = full amount
        List<Echeance> saved = captor.getValue();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getPrincipalAmount().compareTo(amount)).isZero();
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 4: each Echeance has non-null sequenceNumber, dueDate, status EN_ATTENTE (ECHEANCIER-02)
    // ────────────────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    @Test
    void generate_eachEcheanceFieldsPopulated() {
        // Arrange
        Credit credit = buildCredit(new BigDecimal("12000.00"), 12, new BigDecimal("6.00"));

        when(echeancierRepository.save(any(Echeancier.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        ArgumentCaptor<List<Echeance>> captor = ArgumentCaptor.forClass(List.class);
        when(echeanceRepository.saveAll(captor.capture()))
                .thenAnswer(inv -> inv.getArgument(0));

        // Act
        repaymentScheduleService.generate(credit);

        // Assert
        List<Echeance> saved = captor.getValue();
        for (int i = 0; i < saved.size(); i++) {
            Echeance e = saved.get(i);
            assertThat(e.getSequenceNumber()).isNotNull()
                    .as("sequenceNumber at index %d", i);
            assertThat(e.getDueDate()).isNotNull()
                    .as("dueDate at index %d", i);
            assertThat(e.getStatus()).isEqualTo(Echeance.Status.EN_ATTENTE)
                    .as("status at index %d", i);
            assertThat(e.getPrincipalAmount()).isNotNull();
            assertThat(e.getInterestAmount()).isNotNull();
            assertThat(e.getTotalPayment()).isNotNull();
            assertThat(e.getRemainingBalance()).isNotNull();
        }
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 5: echeancierRepository.save is called BEFORE echeanceRepository.saveAll
    //         so the echeancier_id FK is non-null on every Echeance (KEY_LINK)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void generate_savesEcheancierBeforeEcheances() {
        // Arrange
        Credit credit = buildCredit(new BigDecimal("12000.00"), 12, new BigDecimal("6.00"));

        when(echeancierRepository.save(any(Echeancier.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(echeanceRepository.saveAll(anyList()))
                .thenAnswer(inv -> inv.getArgument(0));

        // Act
        repaymentScheduleService.generate(credit);

        // Assert — strict save-order invariant (FK ordering per RESEARCH Pitfall 2)
        InOrder order = inOrder(echeancierRepository, echeanceRepository);
        order.verify(echeancierRepository).save(any(Echeancier.class));
        order.verify(echeanceRepository).saveAll(anyList());
    }
}

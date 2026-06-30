package com.bcms.simulation;

import com.bcms.entity.LoanType;
import com.bcms.exception.ResourceNotFoundException;
import com.bcms.exception.UnprocessableEntityException;
import com.bcms.loantype.LoanTypeRepository;
import com.bcms.simulation.dto.SimulationInstallmentResponse;
import com.bcms.simulation.dto.SimulationRequest;
import com.bcms.simulation.dto.SimulationResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Unit tests for SimulationService — SIM-01, SIM-02, SIM-03.
 *
 * No Spring context — pure Mockito unit test.
 * Covers all behaviors mandated by the plan:
 *  1. Valid simulation returns exactly N installments
 *  2. Sum of all principals equals the requested amount exactly (last-installment rounding)
 *  3. Each installment: totalPayment == principal + interest; remainingBalance >= 0 and decreasing
 *  4. amount below LoanType.minAmount throws UnprocessableEntityException (D-02, T-04-01)
 *  5. amount above LoanType.maxAmount throws UnprocessableEntityException (D-02, T-04-01)
 *  6. durationMonths > LoanType.maxDurationMonths throws UnprocessableEntityException (D-02, T-04-02)
 *  7. loanTypeId not found throws ResourceNotFoundException (404)
 *
 * Threat coverage:
 *  T-04-01: server-side bounds validation prevents tampered amount values
 *  T-04-02: duration cap prevents DoS via giant loop; validated before computation
 */
@ExtendWith(MockitoExtension.class)
class SimulationServiceTest {

    @Mock
    private LoanTypeRepository loanTypeRepository;

    @InjectMocks
    private SimulationService simulationService;

    /** A controlled LoanType with tight bounds for test isolation. */
    private LoanType loanType;

    @BeforeEach
    void setUp() {
        loanType = new LoanType();
        loanType.setCode("PRET_TEST");
        loanType.setLabel("Prêt Test");
        loanType.setDefaultRate(new BigDecimal("5.00"));
        loanType.setMinAmount(new BigDecimal("1000.00"));
        loanType.setMaxAmount(new BigDecimal("50000.00"));
        loanType.setMaxDurationMonths(120);
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private SimulationRequest buildRequest(BigDecimal amount, int duration, BigDecimal rate) {
        SimulationRequest req = new SimulationRequest();
        req.setLoanTypeId(1L);
        req.setAmount(amount);
        req.setDurationMonths(duration);
        req.setAnnualRate(rate);
        return req;
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 1: valid simulation returns exactly N installments (SIM-03)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void simulate_validInput_returnsExactlyNInstallments() {
        // Arrange
        when(loanTypeRepository.findById(1L)).thenReturn(Optional.of(loanType));
        SimulationRequest req = buildRequest(new BigDecimal("12000"), 12, new BigDecimal("6.00"));

        // Act
        SimulationResponse response = simulationService.simulate(req);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getSchedule()).hasSize(12);
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 2: sum of all principals equals the requested amount (SIM-02)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void simulate_sumOfPrincipals_equalsRequestedAmount() {
        // Arrange
        when(loanTypeRepository.findById(1L)).thenReturn(Optional.of(loanType));
        BigDecimal requestedAmount = new BigDecimal("12000.00");
        SimulationRequest req = buildRequest(requestedAmount, 12, new BigDecimal("6.00"));

        // Act
        SimulationResponse response = simulationService.simulate(req);

        // Assert — last installment absorbs rounding so sum must equal amount exactly
        BigDecimal sumPrincipals = response.getSchedule().stream()
                .map(SimulationInstallmentResponse::getPrincipal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sumPrincipals).isEqualByComparingTo(requestedAmount);
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 3: totalPayment == principal + interest; remainingBalance >= 0 and decreasing
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void simulate_eachInstallment_totalPaymentAndBalanceInvariant() {
        // Arrange
        when(loanTypeRepository.findById(1L)).thenReturn(Optional.of(loanType));
        SimulationRequest req = buildRequest(new BigDecimal("12000.00"), 12, new BigDecimal("6.00"));

        // Act
        SimulationResponse response = simulationService.simulate(req);

        // Assert
        BigDecimal previousBalance = null;
        for (SimulationInstallmentResponse inst : response.getSchedule()) {
            // totalPayment == principal + interest
            BigDecimal expectedTotal = inst.getPrincipal().add(inst.getInterest());
            assertThat(inst.getTotalPayment()).isEqualByComparingTo(expectedTotal);

            // remainingBalance >= 0
            assertThat(inst.getRemainingBalance().compareTo(BigDecimal.ZERO)).isGreaterThanOrEqualTo(0);

            // remainingBalance is non-increasing (decreasing or equal for zero-interest edge)
            if (previousBalance != null) {
                assertThat(inst.getRemainingBalance().compareTo(previousBalance))
                        .isLessThanOrEqualTo(0);
            }
            previousBalance = inst.getRemainingBalance();
        }
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 4: amount below minAmount throws UnprocessableEntityException (D-02, T-04-01)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void simulate_amountBelowMinAmount_throwsUnprocessableEntityException() {
        // Arrange
        when(loanTypeRepository.findById(1L)).thenReturn(Optional.of(loanType));
        // loanType.minAmount = 1000.00; use 999.99 (below)
        SimulationRequest req = buildRequest(new BigDecimal("999.99"), 12, new BigDecimal("6.00"));

        // Act + Assert
        assertThatThrownBy(() -> simulationService.simulate(req))
                .isInstanceOf(UnprocessableEntityException.class);
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 5: amount above maxAmount throws UnprocessableEntityException (D-02, T-04-01)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void simulate_amountAboveMaxAmount_throwsUnprocessableEntityException() {
        // Arrange
        when(loanTypeRepository.findById(1L)).thenReturn(Optional.of(loanType));
        // loanType.maxAmount = 50000.00; use 50000.01 (above)
        SimulationRequest req = buildRequest(new BigDecimal("50000.01"), 12, new BigDecimal("6.00"));

        // Act + Assert
        assertThatThrownBy(() -> simulationService.simulate(req))
                .isInstanceOf(UnprocessableEntityException.class);
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 6: durationMonths > maxDurationMonths throws UnprocessableEntityException (D-02, T-04-02)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void simulate_durationAboveMax_throwsUnprocessableEntityException() {
        // Arrange
        when(loanTypeRepository.findById(1L)).thenReturn(Optional.of(loanType));
        // loanType.maxDurationMonths = 120; use 121 (above)
        SimulationRequest req = buildRequest(new BigDecimal("12000.00"), 121, new BigDecimal("6.00"));

        // Act + Assert
        assertThatThrownBy(() -> simulationService.simulate(req))
                .isInstanceOf(UnprocessableEntityException.class);
    }

    // ────────────────────────────────────────────────────────────────────────
    // Test 7: loanTypeId not found throws ResourceNotFoundException (404)
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void simulate_loanTypeNotFound_throwsResourceNotFoundException() {
        // Arrange
        when(loanTypeRepository.findById(99L)).thenReturn(Optional.empty());
        SimulationRequest req = buildRequest(new BigDecimal("12000.00"), 12, new BigDecimal("6.00"));
        req.setLoanTypeId(99L);

        // Act + Assert
        assertThatThrownBy(() -> simulationService.simulate(req))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }
}

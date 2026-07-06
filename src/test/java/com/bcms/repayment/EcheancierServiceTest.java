package com.bcms.repayment;

import com.bcms.entity.Credit;
import com.bcms.entity.Echeancier;
import com.bcms.exception.ResourceNotFoundException;
import com.bcms.repayment.dto.EcheancierResponse;
import com.bcms.repayment.mapper.EcheancierMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/**
 * Unit tests for EcheancierService scope enforcement (ECHEANCIER-04, ECHEANCIER-05).
 *
 * No Spring context — pure Mockito unit test, mirrors RepaymentScheduleServiceTest structure.
 *
 * Covers:
 *  1. getOwnSchedule for a credit the client owns returns a non-empty schedule
 *  2. getOwnSchedule for a credit not owned by the client throws ResourceNotFoundException (404-not-403)
 *  3. getAdvisorSchedule for a portfolio credit returns the schedule
 *  4. getAdvisorSchedule for an out-of-portfolio credit throws ResourceNotFoundException (404-not-403)
 */
@ExtendWith(MockitoExtension.class)
class EcheancierServiceTest {

    @Mock
    private CreditRepository creditRepository;

    @Mock
    private EcheancierRepository echeancierRepository;

    @Mock
    private EcheancierMapper echeancierMapper;

    @InjectMocks
    private EcheancierService echeancierService;

    // ────────────────────────────────────────────────────────────────────────
    // getOwnSchedule
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void getSchedule_ownedByClient_returnsSchedule() {
        Long clientId = 10L;
        Long creditId = 1L;

        Credit credit = new Credit();
        credit.setId(creditId);

        Echeancier echeancier = new Echeancier();
        echeancier.setId(100L);
        echeancier.setCredit(credit);

        EcheancierResponse response = EcheancierResponse.builder()
                .id(100L)
                .creditId(creditId)
                .echeances(List.of(com.bcms.repayment.dto.EcheanceResponse.builder()
                        .id(1L)
                        .sequenceNumber(1)
                        .build()))
                .build();

        when(creditRepository.findByIdAndDemandeCreditClientId(creditId, clientId))
                .thenReturn(Optional.of(credit));
        when(echeancierRepository.findByCreditId(creditId)).thenReturn(Optional.of(echeancier));
        when(echeancierMapper.toResponse(echeancier)).thenReturn(response);

        EcheancierResponse result = echeancierService.getOwnSchedule(clientId, creditId);

        assertThat(result).isNotNull();
        assertThat(result.getEcheances()).isNotEmpty();
    }

    @Test
    void getSchedule_notOwnedByClient_throws404() {
        Long clientId = 10L;
        Long creditId = 1L;

        when(creditRepository.findByIdAndDemandeCreditClientId(creditId, clientId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> echeancierService.getOwnSchedule(clientId, creditId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ────────────────────────────────────────────────────────────────────────
    // getAdvisorSchedule
    // ────────────────────────────────────────────────────────────────────────

    @Test
    void getSchedule_inAdvisorPortfolio_returnsSchedule() {
        Long advisorId = 20L;
        Long creditId = 2L;

        Credit credit = new Credit();
        credit.setId(creditId);

        Echeancier echeancier = new Echeancier();
        echeancier.setId(200L);
        echeancier.setCredit(credit);

        EcheancierResponse response = EcheancierResponse.builder()
                .id(200L)
                .creditId(creditId)
                .echeances(List.of())
                .build();

        when(creditRepository.findByIdAndAdvisorId(creditId, advisorId))
                .thenReturn(Optional.of(credit));
        when(echeancierRepository.findByCreditId(creditId)).thenReturn(Optional.of(echeancier));
        when(echeancierMapper.toResponse(echeancier)).thenReturn(response);

        EcheancierResponse result = echeancierService.getAdvisorSchedule(advisorId, creditId);

        assertThat(result).isNotNull();
        assertThat(result.getCreditId()).isEqualTo(creditId);
    }

    @Test
    void getSchedule_notInAdvisorPortfolio_throws404() {
        Long advisorId = 20L;
        Long creditId = 2L;

        when(creditRepository.findByIdAndAdvisorId(creditId, advisorId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> echeancierService.getAdvisorSchedule(advisorId, creditId))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}

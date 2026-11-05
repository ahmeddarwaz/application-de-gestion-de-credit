package com.bcms.payment.service;

import com.bcms.repayment.EcheanceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OverdueDetectionServiceTest {

    @Mock
    private EcheanceRepository echeanceRepository;

    @InjectMocks
    private OverdueDetectionService overdueDetectionService;

    @Test
    void detectAndFlagOverdueInstallments_callsRepositoryWithAlgiersCutoff() {
        when(echeanceRepository.markOverdueInstallments(any(OffsetDateTime.class), any(OffsetDateTime.class)))
                .thenReturn(5);

        int updated = overdueDetectionService.detectAndFlagOverdueInstallments();

        assertThat(updated).isEqualTo(5);

        ArgumentCaptor<OffsetDateTime> cutoffCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<OffsetDateTime> nowCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(echeanceRepository).markOverdueInstallments(cutoffCaptor.capture(), nowCaptor.capture());

        OffsetDateTime capturedCutoff = cutoffCaptor.getValue();
        assertThat(capturedCutoff).isNotNull();

        LocalDate expectedAlgiersDate = LocalDate.now(ZoneId.of("Africa/Algiers"));
        assertThat(capturedCutoff.atZoneSameInstant(ZoneId.of("Africa/Algiers")).toLocalDate())
                .isEqualTo(expectedAlgiersDate);
        assertThat(nowCaptor.getValue()).isNotNull();
    }
}

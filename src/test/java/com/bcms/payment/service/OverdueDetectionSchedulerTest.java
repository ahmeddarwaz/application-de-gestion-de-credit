package com.bcms.payment.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OverdueDetectionSchedulerTest {

    @Mock
    private OverdueDetectionService overdueDetectionService;

    @InjectMocks
    private OverdueDetectionScheduler scheduler;

    @Test
    void runDailyOverdueCheck_success_invokesService() {
        when(overdueDetectionService.detectAndFlagOverdueInstallments()).thenReturn(3);

        assertDoesNotThrow(() -> scheduler.runDailyOverdueCheck());
        verify(overdueDetectionService).detectAndFlagOverdueInstallments();
    }

    @Test
    void runDailyOverdueCheck_unhandledException_caughtWithoutThrowing() {
        when(overdueDetectionService.detectAndFlagOverdueInstallments())
                .thenThrow(new RuntimeException("Database connection timeout"));

        // D-08 resilience guarantee: must not propagate exception to scheduler thread pool (T-06-07)
        assertDoesNotThrow(() -> scheduler.runDailyOverdueCheck());
    }
}

package com.bcms.payment.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled component running daily overdue detection at 01:00 Africa/Algiers timezone (D-07, RETARD-01, RETARD-02).
 * Incorporates top-level exception handling to guarantee scheduler thread pool resilience (D-08, T-06-07).
 */
@Component
public class OverdueDetectionScheduler {

    private static final Logger log = LoggerFactory.getLogger(OverdueDetectionScheduler.class);
    private final OverdueDetectionService overdueDetectionService;

    public OverdueDetectionScheduler(OverdueDetectionService overdueDetectionService) {
        this.overdueDetectionService = overdueDetectionService;
    }

    @Scheduled(cron = "0 0 1 * * *", zone = "Africa/Algiers")
    public void runDailyOverdueCheck() {
        log.info("Starting daily scheduled overdue detection check (zone: Africa/Algiers)...");
        try {
            int flaggedCount = overdueDetectionService.detectAndFlagOverdueInstallments();
            log.info("Scheduled overdue detection completed successfully. Flagged {} installments as EN_RETARD.", flaggedCount);
        } catch (Exception ex) {
            // D-08 resilience: catch all exceptions to prevent scheduler thread pool death
            log.error("Unhandled error during scheduled overdue detection batch run: {}", ex.getMessage(), ex);
        }
    }
}

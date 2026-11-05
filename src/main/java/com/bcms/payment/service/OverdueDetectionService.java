package com.bcms.payment.service;

import com.bcms.repayment.EcheanceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Service responsible for detecting and flagging overdue installments.
 * Uses the bank's operational timezone (Africa/Algiers) to determine cutoffs (RETARD-01, RETARD-02).
 */
@Service
public class OverdueDetectionService {

    private static final ZoneId BANK_ZONE = ZoneId.of("Africa/Algiers");
    private final EcheanceRepository echeanceRepository;

    public OverdueDetectionService(EcheanceRepository echeanceRepository) {
        this.echeanceRepository = echeanceRepository;
    }

    /**
     * Identifies unpaid installments whose due date has passed (on or before end-of-day in Algiers)
     * and updates their status to EN_RETARD atomically.
     *
     * @return count of updated installment rows
     */
    @Transactional
    public int detectAndFlagOverdueInstallments() {
        OffsetDateTime cutoffDate = LocalDate.now(BANK_ZONE)
                .atTime(LocalTime.MAX)
                .atZone(BANK_ZONE)
                .toOffsetDateTime();

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        return echeanceRepository.markOverdueInstallments(cutoffDate, now);
    }
}

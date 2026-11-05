package com.bcms.payment.controller;

import com.bcms.payment.dto.OverdueCheckResponse;
import com.bcms.payment.service.OverdueDetectionService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Controller exposing endpoints for overdue installment detection management.
 */
@RestController
@RequestMapping("/api/v1/overdue")
public class OverdueController {

    private final OverdueDetectionService overdueDetectionService;

    public OverdueController(OverdueDetectionService overdueDetectionService) {
        this.overdueDetectionService = overdueDetectionService;
    }

    /**
     * Advisor-facing manual trigger endpoint to run overdue detection on demand (D-10, T-06-06).
     *
     * @return summary response containing count of flagged installments and execution timestamp
     */
    @PostMapping("/trigger-check")
    @PreAuthorize("hasRole('CHARGE')")
    public ResponseEntity<OverdueCheckResponse> triggerOverdueCheck() {
        int updated = overdueDetectionService.detectAndFlagOverdueInstallments();
        return ResponseEntity.ok(OverdueCheckResponse.builder()
                .flaggedCount(updated)
                .executionTimestamp(OffsetDateTime.now(ZoneOffset.UTC))
                .message("Overdue check executed successfully")
                .build());
    }
}

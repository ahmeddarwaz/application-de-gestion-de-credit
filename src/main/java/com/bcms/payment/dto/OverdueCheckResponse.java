package com.bcms.payment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/**
 * Response payload for overdue check operations (manual trigger or scheduled execution).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OverdueCheckResponse {

    private int flaggedCount;
    private OffsetDateTime executionTimestamp;
    private String message;
}

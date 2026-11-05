package com.bcms.payment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OverdueInstallmentResponse {

    private Long installmentId;
    private Long creditId;
    private Long clientId;
    private String clientName;
    private String clientEmail;
    private Integer sequenceNumber;
    private OffsetDateTime dueDate;
    private BigDecimal totalPayment;
    private Long daysOverdue;
    private List<ReminderResponse> reminders;
}

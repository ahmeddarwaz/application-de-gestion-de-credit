package com.bcms.payment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentResponse {

    private Long id;
    private Long installmentId;
    private Integer sequenceNumber;
    private Long creditId;
    private OffsetDateTime dueDate;
    private BigDecimal amount;
    private OffsetDateTime paymentDate;
    private String paymentMethod;
    private Long advisorId;
    private String advisorName;
    private OffsetDateTime createdAt;
}

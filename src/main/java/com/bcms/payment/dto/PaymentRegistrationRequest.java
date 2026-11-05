package com.bcms.payment.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class PaymentRegistrationRequest {

    @NotNull(message = "Installment ID is mandatory")
    private Long installmentId;

    @NotNull(message = "Payment amount is mandatory")
    @DecimalMin(value = "0.01", message = "Payment amount must be greater than 0")
    private BigDecimal amount;

    @NotBlank(message = "Payment method is mandatory")
    @Size(max = 50, message = "Payment method must not exceed 50 characters")
    private String paymentMethod;
}

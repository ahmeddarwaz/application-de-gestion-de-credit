package com.bcms.payment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReminderResponse {

    private Long id;
    private Long installmentId;
    private String note;
    private Long advisorId;
    private String advisorName;
    private OffsetDateTime createdAt;
}

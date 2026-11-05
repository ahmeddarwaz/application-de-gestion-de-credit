package com.bcms.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateReminderRequest {

    @NotBlank(message = "Reminder note must not be blank")
    @Size(max = 1000, message = "Reminder note must not exceed 1000 characters")
    private String note;
}

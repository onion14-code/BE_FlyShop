package com.example.demo.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ManualConfirmPaymentRequest {

    @NotBlank(message = "transactionRef is required")
    private String transactionRef;

    private String note;
}
package com.example.demo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PaymentCallbackRequest {

    @NotBlank(message = "transactionRef is required")
    private String transactionRef;

    @NotNull(message = "success flag is required")
    private Boolean success;

    private String rawData;
}
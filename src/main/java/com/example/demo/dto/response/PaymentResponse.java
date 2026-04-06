package com.example.demo.dto.response;

import com.example.demo.enums.PaymentMethod;
import com.example.demo.enums.PaymentProvider;
import com.example.demo.enums.PaymentStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class PaymentResponse {
    private Long id;
    private Long orderId;
    private PaymentProvider provider;
    private PaymentMethod method;
    private BigDecimal amount;
    private PaymentStatus status;
    private String transactionRef;
    private String qrContent;
    private String qrImageUrl;
    private LocalDateTime expiredAt;
    private LocalDateTime paidAt;
    private String failureReason;
    private LocalDateTime createdAt;
}

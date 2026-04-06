package com.example.demo.service;

import com.example.demo.dto.response.PaymentResponse;
import com.example.demo.enums.PaymentProvider;

import java.util.List;

public interface PaymentService {

    PaymentResponse createQrPayment(Long orderId, Long userId, PaymentProvider provider);

    List<PaymentResponse> getPaymentsByOrder(Long orderId, Long userId);

    PaymentResponse manualConfirm(Long orderId, Long userId, String transactionRef, String note);

    void processWebhookCallback(String transactionRef, String rawData, boolean isSuccess);

    void expirePayments();
}
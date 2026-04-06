package com.example.demo.exception;

import org.springframework.http.HttpStatus;

public class PaymentFailedException extends BusinessException {
    public PaymentFailedException(String message) {
        super(HttpStatus.BAD_REQUEST, "PAYMENT_FAILED", message);
    }
}

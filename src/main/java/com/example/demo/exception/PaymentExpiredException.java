package com.example.demo.exception;

import org.springframework.http.HttpStatus;

public class PaymentExpiredException extends BusinessException {
    public PaymentExpiredException(String message) {
        super(HttpStatus.BAD_REQUEST, "PAYMENT_EXPIRED", message);
    }
}

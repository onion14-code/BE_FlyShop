package com.example.demo.exception;

import org.springframework.http.HttpStatus;

public class InsufficientStockException extends BusinessException {
    public InsufficientStockException(String message) {
        super(HttpStatus.BAD_REQUEST, "INSUFFICIENT_STOCK", message);
    }
}

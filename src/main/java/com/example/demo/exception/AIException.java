package com.example.demo.exception;

import org.springframework.http.HttpStatus;

public class AIException extends BusinessException {
    public AIException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "AI_SERVICE_ERROR", message);
    }
}

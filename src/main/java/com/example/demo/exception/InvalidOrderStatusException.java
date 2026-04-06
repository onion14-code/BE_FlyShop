package com.example.demo.exception;

import org.springframework.http.HttpStatus;

public class InvalidOrderStatusException extends BusinessException {
    public InvalidOrderStatusException(String message) {
        super(HttpStatus.BAD_REQUEST, "INVALID_STATE_TRANSITION", message);
    }
}

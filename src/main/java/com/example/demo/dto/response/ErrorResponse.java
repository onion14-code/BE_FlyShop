package com.example.demo.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {

    private boolean success;
    private int status;
    private String code;
    private String message;
    private String path;
    private Map<String, String> details;
    private LocalDateTime timestamp;

    public static ErrorResponse of(int status, String code, String message, String path) {
        return ErrorResponse.builder()
                .success(false)
                .status(status)
                .code(code)
                .message(message)
                .path(path)
                .timestamp(LocalDateTime.now())
                .build();
    }

    public static ErrorResponse validationError(int status, String message, String path, Map<String, String> details) {
        return ErrorResponse.builder()
                .success(false)
                .status(status)
                .code("VALIDATION_ERROR")
                .message(message)
                .path(path)
                .details(details)
                .timestamp(LocalDateTime.now())
                .build();
    }
}

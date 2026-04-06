package com.example.demo.dto.response;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatResponse {

    private String userMessage;
    private String reply;
    private List<ProductResponse> suggestedProducts;
    private LocalDateTime timestamp;
}

package com.example.demo.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AIKeyResponse {

    private Long id;
    private String keyName;
    private String maskedKey;
}

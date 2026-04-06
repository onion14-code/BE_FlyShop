package com.example.demo.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserProfileResponse {
    private Long id;
    private String email;
    private String fullName;
    private String avatar;
    private String phone;
    private String address;
    private String provider;
    private String role;
    private String status;
    private LocalDateTime createdAt;
}

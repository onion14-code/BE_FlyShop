package com.example.demo.service;

import com.example.demo.dto.request.ChangePasswordRequest;
import com.example.demo.dto.request.UpdateProfileRequest;
import com.example.demo.dto.response.UserProfileResponse;

import java.util.List;

public interface UserService {
    UserProfileResponse getMyProfile(Long currentUserId);
    UserProfileResponse updateMyProfile(Long currentUserId, UpdateProfileRequest request);
    void changePassword(Long currentUserId, ChangePasswordRequest request);
    
    // Admin endpoints
    List<UserProfileResponse> getAllUsers();
    UserProfileResponse updateUserStatus(Long targetUserId, String newStatus);
}

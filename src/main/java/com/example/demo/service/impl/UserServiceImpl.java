package com.example.demo.service.impl;

import com.example.demo.dto.request.ChangePasswordRequest;
import com.example.demo.dto.request.UpdateProfileRequest;
import com.example.demo.dto.response.UserProfileResponse;
import com.example.demo.entity.User;
import com.example.demo.enums.AuthProvider;
import com.example.demo.enums.UserStatus;
import com.example.demo.exception.BadRequestException;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.exception.UnauthorizedOperationException;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public UserProfileResponse getMyProfile(Long currentUserId) {
        User user = getUser(currentUserId);
        return mapToDto(user);
    }

    @Override
    @Transactional
    public UserProfileResponse updateMyProfile(Long currentUserId, UpdateProfileRequest request) {
        User user = getUser(currentUserId);

        if (StringUtils.hasText(request.getFullName())) {
            user.setFullName(request.getFullName());
        }
        if (StringUtils.hasText(request.getPhone())) {
            user.setPhone(request.getPhone());
        }
        if (StringUtils.hasText(request.getAddress())) {
            user.setAddress(request.getAddress());
        }
        if (StringUtils.hasText(request.getAvatar())) {
            user.setAvatar(request.getAvatar());
        }

        user = userRepository.save(user);
        return mapToDto(user);
    }

    @Override
    @Transactional
    public void changePassword(Long currentUserId, ChangePasswordRequest request) {
        User user = getUser(currentUserId);

        // Social login users initially have no password
        if (user.getProvider() != AuthProvider.LOCAL && user.getPassword() == null) {
            // They are setting password for the first time
            user.setPassword(passwordEncoder.encode(request.getNewPassword()));
            userRepository.save(user);
            return;
        }

        // Local users must provide old password
        if (!StringUtils.hasText(request.getOldPassword())) {
            throw new BadRequestException("Old password is required for local accounts");
        }

        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BadRequestException("Incorrect old password");
        }

        if (request.getOldPassword().equals(request.getNewPassword())) {
            throw new BadRequestException("New password must be different from old password");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    @Override
    public List<UserProfileResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public UserProfileResponse updateUserStatus(Long targetUserId, String newStatus) {
        User user = getUser(targetUserId);

        try {
            UserStatus status = UserStatus.valueOf(newStatus.toUpperCase());
            user.setStatus(status);
            user = userRepository.save(user);
            return mapToDto(user);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid user status. Allowed values: ACTIVE, INACTIVE, BLOCKED");
        }
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
    }

    private UserProfileResponse mapToDto(User user) {
        return UserProfileResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .avatar(user.getAvatar())
                .phone(user.getPhone())
                .address(user.getAddress())
                .provider(user.getProvider().name())
                .role(user.getRole().getName().name())
                .status(user.getStatus().name())
                .createdAt(user.getCreatedAt())
                .build();
    }
}

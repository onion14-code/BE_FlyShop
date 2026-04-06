package com.example.demo.controller;

import com.example.demo.dto.request.ManualConfirmPaymentRequest;
import com.example.demo.dto.request.PaymentCallbackRequest;
import com.example.demo.dto.response.ApiResponse;
import com.example.demo.dto.response.PaymentResponse;
import com.example.demo.entity.User;
import com.example.demo.enums.PaymentProvider;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;
    private final UserRepository userRepository;

    @PostMapping("/qr/{orderId}")
    @PreAuthorize("hasAuthority('ROLE_USER')")
    public ResponseEntity<ApiResponse<PaymentResponse>> createQrPayment(
            @PathVariable Long orderId,
            @RequestParam(defaultValue = "VIETQR") PaymentProvider provider,
            Authentication authentication) {
        Long userId = getCurrentUserId(authentication);
        PaymentResponse response = paymentService.createQrPayment(orderId, userId, provider);
        return ResponseEntity.ok(ApiResponse.success("QR payment created", response));
    }

    @GetMapping("/order/{orderId}")
    @PreAuthorize("hasAuthority('ROLE_USER')")
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> getPaymentsByOrder(
            @PathVariable Long orderId,
            Authentication authentication) {
        Long userId = getCurrentUserId(authentication);
        List<PaymentResponse> responses = paymentService.getPaymentsByOrder(orderId, userId);
        return ResponseEntity.ok(ApiResponse.success(responses));
    }

    @PostMapping("/{orderId}/confirm-manual")
    @PreAuthorize("hasAuthority('ROLE_USER')")
    public ResponseEntity<ApiResponse<PaymentResponse>> confirmManual(
            @PathVariable Long orderId,
            @Valid @RequestBody ManualConfirmPaymentRequest request,
            Authentication authentication) {
        Long userId = getCurrentUserId(authentication);
        PaymentResponse response = paymentService.manualConfirm(
                orderId,
                userId,
                request.getTransactionRef(),
                request.getNote()
        );
        return ResponseEntity.ok(ApiResponse.success("Payment confirmed manually", response));
    }

    @PostMapping("/callback")
    public ResponseEntity<ApiResponse<String>> handleWebhookCallback(@Valid @RequestBody PaymentCallbackRequest request) {
        paymentService.processWebhookCallback(
                request.getTransactionRef(),
                request.getRawData(),
                request.getSuccess()
        );
        return ResponseEntity.ok(ApiResponse.success("Webhook processed", "OK"));
    }

    private Long getCurrentUserId(Authentication authentication) {
        String email = authentication.getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
        return user.getId();
    }
}
package com.example.demo.controller;

import com.example.demo.dto.request.ChatRequest;
import com.example.demo.dto.response.ApiResponse;
import com.example.demo.dto.response.ChatResponse;
import com.example.demo.entity.User;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ROLE_USER')")
public class ChatController {

    private final ChatService chatService;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    // Standard REST API for historical purpose
    @PostMapping
    public ResponseEntity<ApiResponse<ChatResponse>> sendMessage(
            @Valid @RequestBody ChatRequest request,
            Authentication authentication) {
        Long userId = getCurrentUserId(authentication.getName());
        ChatResponse response = chatService.sendMessage(userId, request.getMessage());
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<List<ChatResponse>>> getHistory(Authentication authentication) {
        Long userId = getCurrentUserId(authentication.getName());
        List<ChatResponse> history = chatService.getHistory(userId);
        return ResponseEntity.ok(ApiResponse.success(history));
    }

    // WebSocket STOMP endpoint
    @MessageMapping("/chat.send")
    public void handleWebSocketChat(@Payload ChatRequest request, Principal principal) {
        String email = principal.getName();
        Long userId = getCurrentUserId(email);
        
        // Execute chat AI logic
        ChatResponse response = chatService.sendMessage(userId, request.getMessage());
        
        // Send response back to this specific user's queue
        messagingTemplate.convertAndSendToUser(
                email, "/queue/reply", response
        );
    }

    private Long getCurrentUserId(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
        return user.getId();
    }
}

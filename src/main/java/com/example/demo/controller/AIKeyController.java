package com.example.demo.controller;

import com.example.demo.dto.request.AIKeyRequest;
import com.example.demo.dto.response.AIKeyResponse;
import com.example.demo.dto.response.ApiResponse;
import com.example.demo.service.AIKeyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/ai-key")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
@RequiredArgsConstructor
public class AIKeyController {

    private final AIKeyService aiKeyService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<AIKeyResponse>>> getAllKeys() {
        List<AIKeyResponse> keys = aiKeyService.getAllKeys();
        return ResponseEntity.ok(ApiResponse.success(keys));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<AIKeyResponse>> saveKey(@Valid @RequestBody AIKeyRequest request) {
        AIKeyResponse response = aiKeyService.saveKey(request);
        return ResponseEntity.ok(ApiResponse.success("API key saved", response));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteKey(@PathVariable Long id) {
        aiKeyService.deleteKey(id);
        return ResponseEntity.ok(ApiResponse.success("API key deleted", null));
    }
}

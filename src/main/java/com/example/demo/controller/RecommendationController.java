package com.example.demo.controller;

import com.example.demo.dto.response.ApiResponse;
import com.example.demo.dto.response.ProductResponse;
import com.example.demo.entity.User;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.RecommendationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/recommendations")
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;
    private final UserRepository userRepository;

    @GetMapping("/related/{productId}")
    public ResponseEntity<ApiResponse<List<ProductResponse>>> getRelated(@PathVariable Long productId) {
        List<ProductResponse> products = recommendationService.getRelatedProducts(productId);
        return ResponseEntity.ok(ApiResponse.success(products));
    }

    @GetMapping("/best-selling")
    public ResponseEntity<ApiResponse<List<ProductResponse>>> getBestSelling() {
        List<ProductResponse> products = recommendationService.getBestSelling();
        return ResponseEntity.ok(ApiResponse.success(products));
    }

    @GetMapping("/personalized")
    public ResponseEntity<ApiResponse<List<ProductResponse>>> getPersonalized(Authentication authentication) {
        String email = authentication.getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
        List<ProductResponse> products = recommendationService.getPersonalized(user.getId());
        return ResponseEntity.ok(ApiResponse.success(products));
    }

    @GetMapping("/ai-insights")
    public ResponseEntity<ApiResponse<com.example.demo.dto.response.AiInsightResponse>> getAiInsights(Authentication authentication) {
        String email = authentication.getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
        com.example.demo.dto.response.AiInsightResponse insight = recommendationService.getAiInsights(user.getId());
        return ResponseEntity.ok(ApiResponse.success("AI generated successfully", insight));
    }
}

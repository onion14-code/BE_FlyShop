package com.example.demo.service;

import com.example.demo.dto.response.ProductResponse;

import java.util.List;

public interface RecommendationService {

    List<ProductResponse> getRelatedProducts(Long productId);

    List<ProductResponse> getBestSelling();

    List<ProductResponse> getPersonalized(Long userId);

    com.example.demo.dto.response.AiInsightResponse getAiInsights(Long userId);
}

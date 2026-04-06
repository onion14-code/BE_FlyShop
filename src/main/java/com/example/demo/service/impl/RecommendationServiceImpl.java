package com.example.demo.service.impl;

import com.example.demo.dto.response.AiInsightResponse;
import com.example.demo.dto.response.ProductResponse;
import com.example.demo.entity.Category;
import com.example.demo.entity.Product;
import com.example.demo.entity.User;
import com.example.demo.entity.UserBehavior;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.repository.OrderItemRepository;
import com.example.demo.repository.ProductRepository;
import com.example.demo.repository.UserBehaviorRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.AIProviderClient;
import com.example.demo.service.RecommendationService;
import com.example.demo.util.DtoMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendationServiceImpl implements RecommendationService {

    private final ProductRepository productRepository;
    private final OrderItemRepository orderItemRepository;
    private final UserBehaviorRepository userBehaviorRepository;
    private final UserRepository userRepository;
    private final AIProviderClient aiProviderClient;

    // ========================
    // PRODUCT RECOMMENDATION
    // ========================

    @Override
    public List<ProductResponse> getRelatedProducts(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));

        return productRepository.findByCategory(product.getCategory())
                .stream()
                .filter(p -> !p.getId().equals(productId))
                .limit(10)
                .map(DtoMapper::toProductResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<ProductResponse> getBestSelling() {
        List<Product> topProducts = orderItemRepository.findTopSellingProducts();

        if (topProducts.isEmpty()) {
            return productRepository.findAll()
                    .stream()
                    .limit(10)
                    .map(DtoMapper::toProductResponse)
                    .collect(Collectors.toList());
        }

        return topProducts.stream()
                .limit(10)
                .map(DtoMapper::toProductResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<ProductResponse> getPersonalized(Long userId) {
        List<Product> interactedProducts = userBehaviorRepository.findMostInteractedProducts(userId);

        if (interactedProducts.isEmpty()) {
            return getBestSelling();
        }

        List<Category> preferredCategories = interactedProducts.stream()
                .map(Product::getCategory)
                .filter(category -> category != null)
                .distinct()
                .limit(3)
                .toList();

        return preferredCategories.stream()
                .flatMap(category -> productRepository.findByCategory(category).stream())
                .filter(p -> interactedProducts.stream().noneMatch(ip -> ip.getId().equals(p.getId())))
                .distinct()
                .limit(10)
                .map(DtoMapper::toProductResponse)
                .collect(Collectors.toList());
    }

    // ========================
    // AI INSIGHT (FIXED)
    // ========================

    @Override
    @Cacheable(value = "ai_insight", key = "#userId")
    public AiInsightResponse getAiInsights(Long userId) {

        log.info("Generating AI insight for userId={}", userId);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        List<UserBehavior> recentBehaviors = userBehaviorRepository
                .findByUserOrderByCreatedAtDesc(user)
                .stream()
                .limit(10) // 🔥 giảm từ 20 → 10
                .toList();

        if (recentBehaviors.isEmpty()) {
            return new AiInsightResponse(
                    "Hệ thống chưa ghi nhận hành vi. Hãy khám phá thêm để nhận gợi ý tốt hơn!"
            );
        }

        String prompt = buildPrompt(recentBehaviors);

        try {
            String aiMessage = aiProviderClient.generateResponse(prompt);
            return new AiInsightResponse(aiMessage);

        } catch (Exception e) {
            log.error("AI insight generation failed for userId={}", userId, e);

            return new AiInsightResponse(
                    "Hiện tại AI đang bận. Dựa trên hành vi gần đây, bạn có vẻ quan tâm đến các sản phẩm tương tự."
            );
        }
    }

    // ========================
    // PRIVATE HELPERS
    // ========================

    private String buildPrompt(List<UserBehavior> behaviors) {

        String behaviorSummary = behaviors.stream()
                .map(ub -> "- " +
                        ub.getActionType().name() +
                        " sản phẩm: " +
                        ub.getProduct().getName() +
                        " (Loại: " +
                        (ub.getProduct().getCategory() != null
                                ? ub.getProduct().getCategory().getName()
                                : "Không xác định") +
                        ")")
                .collect(Collectors.joining("\n"));

        return """
                Bạn là AI tư vấn bán hàng.
                Dựa vào hành vi dưới đây, hãy đưa ra lời gợi ý mua hàng NGẮN GỌN (3 câu):

                %s
                """.formatted(behaviorSummary);
    }
}
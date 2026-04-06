package com.example.demo.service.impl;

import com.example.demo.entity.Product;
import com.example.demo.entity.User;
import com.example.demo.entity.UserBehavior;
import com.example.demo.enums.BehaviorType;
import com.example.demo.repository.ProductRepository;
import com.example.demo.repository.UserBehaviorRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.TrackingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class TrackingServiceImpl implements TrackingService {

    private final UserBehaviorRepository userBehaviorRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    @Override
    @Async
    public void logBehavior(Long userId, Long productId, BehaviorType actionType) {
        if (userId == null || productId == null) return;
        
        try {
            User user = userRepository.findById(userId).orElse(null);
            Product product = productRepository.findById(productId).orElse(null);

            if (user != null && product != null) {
                UserBehavior behavior = UserBehavior.builder()
                        .user(user)
                        .product(product)
                        .actionType(actionType)
                        .build();
                userBehaviorRepository.save(behavior);
                // System.out.println("Tracked " + actionType + " on Product " + productId + " by " + userId);
            }
        } catch (Exception e) {
            log.warn("Failed to log user behavior in background: {}", e.getMessage());
        }
    }
}

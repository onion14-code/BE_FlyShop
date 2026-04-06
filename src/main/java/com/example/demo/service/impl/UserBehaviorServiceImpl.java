package com.example.demo.service.impl;

import com.example.demo.entity.Product;
import com.example.demo.entity.User;
import com.example.demo.entity.UserBehavior;
import com.example.demo.enums.BehaviorType;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.repository.ProductRepository;
import com.example.demo.repository.UserBehaviorRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.UserBehaviorService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserBehaviorServiceImpl implements UserBehaviorService {

    private final UserBehaviorRepository userBehaviorRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    @Override
    public void trackBehavior(Long userId, Long productId, BehaviorType actionType) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));

        UserBehavior behavior = UserBehavior.builder()
                .user(user)
                .product(product)
                .actionType(actionType)
                .build();

        userBehaviorRepository.save(behavior);
    }
}

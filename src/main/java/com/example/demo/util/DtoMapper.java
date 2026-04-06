package com.example.demo.util;

import com.example.demo.dto.response.OrderResponse;
import com.example.demo.dto.response.ProductResponse;
import com.example.demo.dto.response.CategoryResponse;
import com.example.demo.dto.response.UserResponse;
import com.example.demo.entity.Order;
import com.example.demo.entity.Product;
import com.example.demo.entity.User;

import java.util.stream.Collectors;

/**
 * Centralized Entity → DTO mapper.
 * Ensures entities are never exposed directly to the API layer.
 */
public final class DtoMapper {

    private DtoMapper() {}

    // ── User ────────────────────────────────────────────────

    public static UserResponse toUserResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .avatar(user.getAvatar())
                .provider(user.getProvider().name())
                .role(user.getRole().getName().name())
                .build();
    }

    // ── Product ─────────────────────────────────────────────

    public static ProductResponse toProductResponse(Product product) {
        return ProductResponse.builder()
                .id(product.getId())
                .name(product.getName())
                .description(product.getDescription())
                .price(product.getPrice())
                .imageUrl(product.getImageUrl())
                .category(product.getCategory() != null ? CategoryResponse.builder()
                        .id(product.getCategory().getId())
                        .name(product.getCategory().getName())
                        .description(product.getCategory().getDescription())
                        .build() : null)
                .quantity(product.getQuantity())
                .createdAt(product.getCreatedAt())
                .build();
    }

    // ── Order ───────────────────────────────────────────────

    public static OrderResponse toOrderResponse(Order order) {
        return OrderResponse.builder()
                .id(order.getId())
                .status(order.getStatus().name())
                .totalAmount(order.getTotalAmount())
                .createdAt(order.getCreatedAt())
                .items(order.getOrderItems().stream()
                        .map(item -> OrderResponse.OrderItemResponse.builder()
                                .productId(item.getProduct().getId())
                                .productName(item.getProduct().getName())
                                .quantity(item.getQuantity())
                                .price(item.getPrice())
                                .build())
                        .collect(Collectors.toList()))
                .build();
    }
}

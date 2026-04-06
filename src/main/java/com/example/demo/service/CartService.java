package com.example.demo.service;

import com.example.demo.dto.request.CartItemRequest;
import com.example.demo.dto.response.CartResponse;

public interface CartService {
    
    CartResponse getMyCart(Long userId);
    
    CartResponse addItem(Long userId, CartItemRequest request);
    
    CartResponse updateItemQuantity(Long userId, Long cartItemId, Integer quantity);
    
    CartResponse removeItem(Long userId, Long cartItemId);
    
    void clearCart(Long userId);
}

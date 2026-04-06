package com.example.demo.service;

import com.example.demo.dto.request.OrderRequest;
import com.example.demo.dto.response.OrderResponse;
import com.example.demo.enums.OrderStatus;

import java.util.List;

public interface OrderService {

    OrderResponse createOrder(Long userId, OrderRequest request);

    OrderResponse checkoutFromCart(Long userId);

    List<OrderResponse> findByUser(Long userId);

    List<OrderResponse> findAll();

    OrderResponse cancelOrder(Long orderId, Long userId);

    OrderResponse updateStatus(Long orderId, OrderStatus targetStatus, String note);

    void markOrderPaid(Long orderId);

    void markOrderPaymentFailed(Long orderId, String reason);

    void markOrderExpired(Long orderId, String reason);
}
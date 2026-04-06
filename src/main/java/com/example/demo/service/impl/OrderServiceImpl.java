package com.example.demo.service.impl;

import com.example.demo.dto.request.OrderRequest;
import com.example.demo.dto.response.OrderResponse;
import com.example.demo.entity.Cart;
import com.example.demo.entity.Order;
import com.example.demo.entity.OrderItem;
import com.example.demo.entity.Product;
import com.example.demo.entity.User;
import com.example.demo.enums.BehaviorType;
import com.example.demo.enums.OrderStatus;
import com.example.demo.exception.BadRequestException;
import com.example.demo.exception.InsufficientStockException;
import com.example.demo.exception.InvalidOrderStatusException;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.repository.CartRepository;
import com.example.demo.repository.OrderRepository;
import com.example.demo.repository.ProductRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.OrderService;
import com.example.demo.service.TrackingService;
import com.example.demo.util.DtoMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final TrackingService trackingService;

    @Override
    @Transactional
    public OrderResponse createOrder(Long userId, OrderRequest request) {
        User user = getUser(userId);
        validateOrderRequest(request);

        Order order = createOrderInternal(user, request.getItems());

        log.info("Created order {} for user {} with status {}", order.getId(), userId, order.getStatus());
        return DtoMapper.toOrderResponse(order);
    }

    @Override
    @Transactional
    public OrderResponse checkoutFromCart(Long userId) {
        User user = getUser(userId);

        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart", "userId", userId));

        if (cart.getItems() == null || cart.getItems().isEmpty()) {
            throw new BadRequestException("Cart is empty");
        }

        List<OrderRequest.OrderItemRequest> items = cart.getItems().stream()
                .map(item -> new OrderRequest.OrderItemRequest(item.getProduct().getId(), item.getQuantity()))
                .collect(Collectors.toList());

        validateOrderRequest(new OrderRequest(items));

        Order order = createOrderInternal(user, items);

        cart.getItems().clear();
        cartRepository.save(cart);

        log.info("Checkout cart success for user {}, created order {}", userId, order.getId());
        return DtoMapper.toOrderResponse(order);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> findByUser(Long userId) {
        getUser(userId);
        return orderRepository.findAllByUserIdWithDetails(userId)
                .stream()
                .map(DtoMapper::toOrderResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> findAll() {
        return orderRepository.findAllWithDetails()
                .stream()
                .map(DtoMapper::toOrderResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public OrderResponse cancelOrder(Long orderId, Long userId) {
        Order order = orderRepository.findByIdAndUserIdForUpdate(orderId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "id", orderId));

        validateTransition(order.getStatus(), OrderStatus.CANCELLED);

        OrderStatus current = order.getStatus();
        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);

        if (shouldRestoreStock(current, OrderStatus.CANCELLED)) {
            restoreStock(order);
        }

        log.info("User {} cancelled order {}", userId, orderId);
        return DtoMapper.toOrderResponse(order);
    }

    @Override
    @Transactional
    public OrderResponse updateStatus(Long orderId, OrderStatus targetStatus, String note) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "id", orderId));

        validateTransition(order.getStatus(), targetStatus);

        OrderStatus current = order.getStatus();
        order.setStatus(targetStatus);
        orderRepository.save(order);

        if (shouldRestoreStock(current, targetStatus)) {
            restoreStock(order);
        }

        log.info(
                "Admin updated order {} from {} to {}. note={}",
                orderId,
                current,
                targetStatus,
                note
        );

        return DtoMapper.toOrderResponse(order);
    }

    @Override
    @Transactional
    public void markOrderPaid(Long orderId) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "id", orderId));

        if (order.getStatus() == OrderStatus.PAID
                || order.getStatus() == OrderStatus.CONFIRMED
                || order.getStatus() == OrderStatus.PROCESSING
                || order.getStatus() == OrderStatus.SHIPPED
                || order.getStatus() == OrderStatus.DELIVERED) {
            log.info("Order {} already moved beyond payment stage. Current status={}", orderId, order.getStatus());
            return;
        }

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new InvalidOrderStatusException(
                    "Cannot mark order as PAID from state: " + order.getStatus()
            );
        }

        order.setStatus(OrderStatus.PAID);
        orderRepository.save(order);

        log.info("Marked order {} as PAID", orderId);
    }

    @Override
    @Transactional
    public void markOrderPaymentFailed(Long orderId, String reason) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "id", orderId));

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            log.info("Skip mark PAYMENT_FAILED for order {} because current status={}", orderId, order.getStatus());
            return;
        }

        order.setStatus(OrderStatus.PAYMENT_FAILED);
        orderRepository.save(order);
        restoreStock(order);

        log.warn("Marked order {} as PAYMENT_FAILED. reason={}", orderId, reason);
    }

    @Override
    @Transactional
    public void markOrderExpired(Long orderId, String reason) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "id", orderId));

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            log.info("Skip mark EXPIRED for order {} because current status={}", orderId, order.getStatus());
            return;
        }

        order.setStatus(OrderStatus.EXPIRED);
        orderRepository.save(order);
        restoreStock(order);

        log.warn("Marked order {} as EXPIRED. reason={}", orderId, reason);
    }

    private Order createOrderInternal(User user, List<OrderRequest.OrderItemRequest> requests) {
        Order order = Order.builder()
                .user(user)
                .status(OrderStatus.PENDING_PAYMENT)
                .totalAmount(BigDecimal.ZERO)
                .build();

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (OrderRequest.OrderItemRequest itemReq : requests) {
            Product product = productRepository.findById(itemReq.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product", "id", itemReq.getProductId()));

            if (product.getQuantity() < itemReq.getQuantity()) {
                throw new InsufficientStockException(
                        "Insufficient stock for product: " + product.getName() + ". Available: " + product.getQuantity()
                );
            }

            int updatedRows = productRepository.deductStock(product.getId(), itemReq.getQuantity());
            if (updatedRows == 0) {
                throw new InsufficientStockException(
                        "Insufficient stock for product: " + product.getName()
                );
            }

            BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            totalAmount = totalAmount.add(lineTotal);

            OrderItem orderItem = OrderItem.builder()
                    .order(order)
                    .product(product)
                    .quantity(itemReq.getQuantity())
                    .price(product.getPrice())
                    .build();

            order.getOrderItems().add(orderItem);

            trackingService.logBehavior(user.getId(), product.getId(), BehaviorType.PURCHASE);
        }

        order.setTotalAmount(totalAmount);
        return orderRepository.save(order);
    }

    private void validateOrderRequest(OrderRequest request) {
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new BadRequestException("Order must contain at least one item");
        }

        Set<Long> productIds = new HashSet<>();
        for (OrderRequest.OrderItemRequest item : request.getItems()) {
            if (item.getProductId() == null) {
                throw new BadRequestException("Product ID is required");
            }
            if (item.getQuantity() == null || item.getQuantity() < 1) {
                throw new BadRequestException("Quantity must be at least 1");
            }
            if (!productIds.add(item.getProductId())) {
                throw new BadRequestException("Duplicate product in order: " + item.getProductId());
            }
        }
    }

    private void validateTransition(OrderStatus current, OrderStatus target) {
        if (current == target) {
            return;
        }

        boolean valid = switch (current) {
            case PENDING_PAYMENT -> target == OrderStatus.PAID
                    || target == OrderStatus.CANCELLED
                    || target == OrderStatus.PAYMENT_FAILED
                    || target == OrderStatus.EXPIRED;
            case PAID -> target == OrderStatus.CONFIRMED
                    || target == OrderStatus.CANCELLED;
            case CONFIRMED -> target == OrderStatus.PROCESSING
                    || target == OrderStatus.CANCELLED;
            case PROCESSING -> target == OrderStatus.SHIPPED
                    || target == OrderStatus.CANCELLED;
            case SHIPPED -> target == OrderStatus.DELIVERED;
            case DELIVERED, CANCELLED, PAYMENT_FAILED, EXPIRED -> false;
        };

        if (!valid) {
            throw new InvalidOrderStatusException(
                    "Invalid order status transition from " + current + " to " + target
            );
        }
    }

    private boolean shouldRestoreStock(OrderStatus current, OrderStatus target) {
        if ((target == OrderStatus.PAYMENT_FAILED || target == OrderStatus.EXPIRED)
                && current == OrderStatus.PENDING_PAYMENT) {
            return true;
        }

        return target == OrderStatus.CANCELLED
                && (current == OrderStatus.PENDING_PAYMENT
                || current == OrderStatus.PAID
                || current == OrderStatus.CONFIRMED
                || current == OrderStatus.PROCESSING);
    }

    private void restoreStock(Order order) {
        for (OrderItem item : order.getOrderItems()) {
            productRepository.restoreStock(item.getProduct().getId(), item.getQuantity());
        }
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
    }
}
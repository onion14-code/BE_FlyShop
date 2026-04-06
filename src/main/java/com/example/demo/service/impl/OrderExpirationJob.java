package com.example.demo.service.impl;

import com.example.demo.entity.Order;
import com.example.demo.enums.OrderStatus;
import com.example.demo.enums.PaymentStatus;
import com.example.demo.repository.OrderRepository;
import com.example.demo.repository.PaymentTransactionRepository;
import com.example.demo.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderExpirationJob {

    private final OrderRepository orderRepository;
    private final PaymentTransactionRepository paymentRepository;
    private final OrderService orderService;

    @Scheduled(fixedRate = 300000)
    @Transactional
    public void expireUnpaidOrdersWithoutAnyPendingPayment() {
        LocalDateTime expirationTime = LocalDateTime.now().minusMinutes(15);

        List<Order> candidates = orderRepository.findByStatusAndCreatedAtBefore(
                OrderStatus.PENDING_PAYMENT,
                expirationTime
        );

        for (Order order : candidates) {
            try {
                if (paymentRepository.existsByOrderAndStatus(order, PaymentStatus.PENDING)) {
                    continue;
                }

                orderService.markOrderExpired(order.getId(), "Order expired without any active payment");
                log.info("Expired unpaid order {}", order.getId());
            } catch (Exception ex) {
                log.error("Failed to expire unpaid order {}", order.getId(), ex);
            }
        }
    }
}
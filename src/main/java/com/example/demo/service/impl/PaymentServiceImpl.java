package com.example.demo.service.impl;

import com.example.demo.dto.response.PaymentResponse;
import com.example.demo.entity.Order;
import com.example.demo.entity.PaymentTransaction;
import com.example.demo.enums.OrderStatus;
import com.example.demo.enums.PaymentMethod;
import com.example.demo.enums.PaymentProvider;
import com.example.demo.enums.PaymentStatus;
import com.example.demo.exception.BadRequestException;
import com.example.demo.exception.InvalidOrderStatusException;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.exception.UnauthorizedOperationException;
import com.example.demo.repository.OrderRepository;
import com.example.demo.repository.PaymentTransactionRepository;
import com.example.demo.service.OrderService;
import com.example.demo.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private static final long PAYMENT_EXPIRE_MINUTES = 15L;

    private final PaymentTransactionRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final OrderService orderService;

    @Override
    @Transactional
    public PaymentResponse createQrPayment(Long orderId, Long userId, PaymentProvider provider) {
        Order order = orderRepository.findByIdAndUserIdForUpdate(orderId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "id", orderId));

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new InvalidOrderStatusException("Order is not waiting for payment. Current status: " + order.getStatus());
        }

        cancelAllPendingPayments(order, "Superseded by a newly generated payment");

        String transactionRef = generateTransactionRef(order.getId());
        LocalDateTime expiredAt = LocalDateTime.now().plusMinutes(PAYMENT_EXPIRE_MINUTES);

        PaymentTransaction payment = PaymentTransaction.builder()
                .order(order)
                .provider(provider)
                .method(PaymentMethod.BANK_TRANSFER_QR)
                .amount(order.getTotalAmount())
                .status(PaymentStatus.PENDING)
                .transactionRef(transactionRef)
                .qrContent("MOCK_QR_DATA_" + transactionRef + "_AMOUNT_" + order.getTotalAmount())
                .qrImageUrl("https://mock-qr-gen.com/" + transactionRef)
                .expiredAt(expiredAt)
                .build();

        payment = paymentRepository.save(payment);

        log.info("Created payment {} for order {}", transactionRef, orderId);
        return toResponse(payment);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentResponse> getPaymentsByOrder(Long orderId, Long userId) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "id", orderId));

        return paymentRepository.findByOrderOrderByCreatedAtDesc(order)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public PaymentResponse manualConfirm(Long orderId, Long userId, String transactionRef, String note) {
        Order order = orderRepository.findByIdAndUserIdForUpdate(orderId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "id", orderId));

        PaymentTransaction payment = paymentRepository.findByTransactionRefForUpdate(transactionRef)
                .orElseThrow(() -> new ResourceNotFoundException("PaymentTransaction", "ref", transactionRef));

        validatePaymentOwnership(order, payment, orderId);

        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            log.info("Payment {} already confirmed before. Return existing result.", transactionRef);
            return toResponse(payment);
        }

        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new BadRequestException("Payment is not in PENDING state. Current status: " + payment.getStatus());
        }

        if (payment.getExpiredAt() != null && payment.getExpiredAt().isBefore(LocalDateTime.now())) {
            payment.setStatus(PaymentStatus.EXPIRED);
            payment.setFailureReason("Manual confirmation attempted after expiration");
            payment.setRawCallbackData(note);
            paymentRepository.save(payment);

            if (!hasOtherPendingPayments(order, transactionRef)) {
                orderService.markOrderExpired(orderId, "Manual confirmation after payment expired");
            }

            throw new BadRequestException("Payment has already expired");
        }

        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setPaidAt(LocalDateTime.now());
        payment.setRawCallbackData(note != null ? note : "Manual confirmation");
        paymentRepository.save(payment);

        cancelOtherPendingPayments(order, transactionRef, "Cancelled because another payment succeeded");
        orderService.markOrderPaid(orderId);

        log.info("Manual confirm success for payment {} and order {}", transactionRef, orderId);
        return toResponse(payment);
    }

    @Override
    @Transactional
    public void processWebhookCallback(String transactionRef, String rawData, boolean isSuccess) {
        PaymentTransaction payment = paymentRepository.findByTransactionRefForUpdate(transactionRef)
                .orElseThrow(() -> new ResourceNotFoundException("PaymentTransaction", "ref", transactionRef));

        Order order = orderRepository.findByIdForUpdate(payment.getOrder().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order", "id", payment.getOrder().getId()));

        payment.setRawCallbackData(rawData);

        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            log.info("Ignore duplicate success callback for {}", transactionRef);
            return;
        }

        if (payment.getStatus() == PaymentStatus.CANCELLED
                || payment.getStatus() == PaymentStatus.EXPIRED
                || payment.getStatus() == PaymentStatus.FAILED) {
            log.info("Ignore callback for terminal payment {} status={}", transactionRef, payment.getStatus());
            return;
        }

        if (isSuccess) {
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setPaidAt(LocalDateTime.now());
            paymentRepository.save(payment);

            cancelOtherPendingPayments(order, transactionRef, "Cancelled because another payment succeeded");
            orderService.markOrderPaid(order.getId());

            log.info("Webhook marked payment {} SUCCESS", transactionRef);
            return;
        }

        if (payment.getExpiredAt() != null && payment.getExpiredAt().isBefore(LocalDateTime.now())) {
            payment.setStatus(PaymentStatus.EXPIRED);
            payment.setFailureReason("Payment expired before successful callback");
            paymentRepository.save(payment);

            if (!hasOtherPendingPayments(order, transactionRef)) {
                orderService.markOrderExpired(order.getId(), "All payment attempts expired");
            }

            log.info("Webhook marked payment {} EXPIRED", transactionRef);
            return;
        }

        payment.setStatus(PaymentStatus.FAILED);
        payment.setFailureReason("Provider callback reported failure");
        paymentRepository.save(payment);

        if (!hasOtherPendingPayments(order, transactionRef)) {
            orderService.markOrderPaymentFailed(order.getId(), "All payment attempts failed");
        }

        log.info("Webhook marked payment {} FAILED", transactionRef);
    }

    @Override
    @Scheduled(fixedRate = 60000)
    @Transactional
    public void expirePayments() {
        List<PaymentTransaction> expiredPayments = paymentRepository.findByStatusAndExpiredAtBefore(
                PaymentStatus.PENDING,
                LocalDateTime.now()
        );

        for (PaymentTransaction payment : expiredPayments) {
            try {
                PaymentTransaction lockedPayment = paymentRepository.findByTransactionRefForUpdate(payment.getTransactionRef())
                        .orElse(null);

                if (lockedPayment == null || lockedPayment.getStatus() != PaymentStatus.PENDING) {
                    continue;
                }

                Order order = orderRepository.findByIdForUpdate(lockedPayment.getOrder().getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Order", "id", lockedPayment.getOrder().getId()));

                lockedPayment.setStatus(PaymentStatus.EXPIRED);
                lockedPayment.setFailureReason("Expired by scheduler");
                paymentRepository.save(lockedPayment);

                if (!hasOtherPendingPayments(order, lockedPayment.getTransactionRef())) {
                    orderService.markOrderExpired(order.getId(), "All payment attempts expired by scheduler");
                }

                log.info("Expired payment {} for order {}", lockedPayment.getTransactionRef(), order.getId());
            } catch (Exception ex) {
                log.error("Failed to expire payment {}", payment.getTransactionRef(), ex);
            }
        }
    }

    private void validatePaymentOwnership(Order order, PaymentTransaction payment, Long orderId) {
        if (!payment.getOrder().getId().equals(orderId)) {
            throw new UnauthorizedOperationException("Transaction reference does not belong to this order");
        }

        if (!payment.getOrder().getId().equals(order.getId())) {
            throw new UnauthorizedOperationException("You are not allowed to confirm this payment");
        }
    }

    private void cancelAllPendingPayments(Order order, String reason) {
        List<PaymentTransaction> pendingPayments = paymentRepository.findByOrderAndStatus(order, PaymentStatus.PENDING);
        for (PaymentTransaction pending : pendingPayments) {
            pending.setStatus(PaymentStatus.CANCELLED);
            pending.setFailureReason(reason);
            paymentRepository.save(pending);
        }
    }

    private void cancelOtherPendingPayments(Order order, String keepTransactionRef, String reason) {
        List<PaymentTransaction> pendingPayments = paymentRepository.findByOrderAndStatus(order, PaymentStatus.PENDING);
        for (PaymentTransaction pending : pendingPayments) {
            if (!pending.getTransactionRef().equals(keepTransactionRef)) {
                pending.setStatus(PaymentStatus.CANCELLED);
                pending.setFailureReason(reason);
                paymentRepository.save(pending);
            }
        }
    }

    private boolean hasOtherPendingPayments(Order order, String excludeTransactionRef) {
        return paymentRepository.findByOrderAndStatus(order, PaymentStatus.PENDING)
                .stream()
                .anyMatch(payment -> !payment.getTransactionRef().equals(excludeTransactionRef));
    }

    private String generateTransactionRef(Long orderId) {
        return "TXN-" + orderId + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
    }

    private PaymentResponse toResponse(PaymentTransaction payment) {
        return PaymentResponse.builder()
                .id(payment.getId())
                .orderId(payment.getOrder().getId())
                .provider(payment.getProvider())
                .method(payment.getMethod())
                .amount(payment.getAmount())
                .status(payment.getStatus())
                .transactionRef(payment.getTransactionRef())
                .qrContent(payment.getQrContent())
                .qrImageUrl(payment.getQrImageUrl())
                .expiredAt(payment.getExpiredAt())
                .paidAt(payment.getPaidAt())
                .failureReason(payment.getFailureReason())
                .createdAt(payment.getCreatedAt())
                .build();
    }
}
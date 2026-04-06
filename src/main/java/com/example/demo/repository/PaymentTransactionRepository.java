package com.example.demo.repository;

import com.example.demo.entity.Order;
import com.example.demo.entity.PaymentTransaction;
import com.example.demo.enums.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    @EntityGraph(attributePaths = {"order"})
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PaymentTransaction p where p.transactionRef = :transactionRef")
    Optional<PaymentTransaction> findByTransactionRefForUpdate(@Param("transactionRef") String transactionRef);

    Optional<PaymentTransaction> findByTransactionRef(String transactionRef);

    List<PaymentTransaction> findByOrderOrderByCreatedAtDesc(Order order);

    List<PaymentTransaction> findByStatusAndExpiredAtBefore(PaymentStatus status, LocalDateTime time);

    List<PaymentTransaction> findByOrderAndStatus(Order order, PaymentStatus status);

    boolean existsByOrderAndStatus(Order order, PaymentStatus status);
}
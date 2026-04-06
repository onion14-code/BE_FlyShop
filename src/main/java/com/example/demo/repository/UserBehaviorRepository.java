package com.example.demo.repository;

import com.example.demo.entity.Product;
import com.example.demo.entity.User;
import com.example.demo.entity.UserBehavior;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserBehaviorRepository extends JpaRepository<UserBehavior, Long> {

    List<UserBehavior> findByUserOrderByCreatedAtDesc(User user);

    @Query("SELECT ub.product FROM UserBehavior ub WHERE ub.user.id = :userId GROUP BY ub.product ORDER BY COUNT(ub) DESC")
    List<Product> findMostInteractedProducts(@Param("userId") Long userId);
}

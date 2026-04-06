package com.example.demo.service;

import com.example.demo.enums.BehaviorType;

public interface UserBehaviorService {

    void trackBehavior(Long userId, Long productId, BehaviorType actionType);
}

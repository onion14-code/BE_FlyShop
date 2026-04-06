package com.example.demo.service;

import com.example.demo.enums.BehaviorType;

public interface TrackingService {
    void logBehavior(Long userId, Long productId, BehaviorType actionType);
}

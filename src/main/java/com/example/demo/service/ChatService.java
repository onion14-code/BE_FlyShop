package com.example.demo.service;

import com.example.demo.dto.response.ChatResponse;

import java.util.List;

public interface ChatService {

    ChatResponse sendMessage(Long userId, String message);

    List<ChatResponse> getHistory(Long userId);
}

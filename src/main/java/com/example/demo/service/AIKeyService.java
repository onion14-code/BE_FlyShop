package com.example.demo.service;

import com.example.demo.dto.request.AIKeyRequest;
import com.example.demo.dto.response.AIKeyResponse;

import java.util.List;

public interface AIKeyService {

    AIKeyResponse saveKey(AIKeyRequest request);

    List<AIKeyResponse> getAllKeys();

    void deleteKey(Long id);

    String getDecryptedKey(String keyName);
}

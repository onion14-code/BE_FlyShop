package com.example.demo.service.impl;

import com.example.demo.dto.request.AIKeyRequest;
import com.example.demo.dto.response.AIKeyResponse;
import com.example.demo.exception.BadRequestException;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.service.AIKeyService;
import com.example.demo.util.AESUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AIKeyServiceImpl implements AIKeyService {

    private final AESUtil aesUtil;
    private final ObjectMapper objectMapper;
    private static final String SECRETS_FILE = "data/secrets/ai_api_key.json";
    
    // In-memory model representing the stored keys inside the JSON file
    private static class SecretEntry {
        public Long id;
        public String keyName;
        public String encryptedKey;
    }

    private List<SecretEntry> readSecrets() {
        File file = new File(SECRETS_FILE);
        if (!file.exists()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(file, new TypeReference<List<SecretEntry>>() {});
        } catch (IOException e) {
            log.error("Failed to read secret file", e);
            throw new BadRequestException("Internal error reading secret config");
        }
    }

    private void writeSecrets(List<SecretEntry> secrets) {
        File file = new File(SECRETS_FILE);
        try {
            file.getParentFile().mkdirs();
            objectMapper.writeValue(file, secrets);
        } catch (IOException e) {
            log.error("Failed to write secret file", e);
            throw new BadRequestException("Internal error writing secret config");
        }
    }

    @Override
    public AIKeyResponse saveKey(AIKeyRequest request) {
        try {
            String encryptedKey = aesUtil.encrypt(request.getApiKey());
            List<SecretEntry> secrets = readSecrets();
            
            SecretEntry entry = secrets.stream()
                .filter(s -> s.keyName.equals(request.getKeyName()))
                .findFirst()
                .orElse(null);
                
            if (entry != null) {
                entry.encryptedKey = encryptedKey;
            } else {
                entry = new SecretEntry();
                entry.id = System.currentTimeMillis(); // Mock ID sequence
                entry.keyName = request.getKeyName();
                entry.encryptedKey = encryptedKey;
                secrets.add(entry);
            }
            
            writeSecrets(secrets);

            return AIKeyResponse.builder()
                    .id(entry.id)
                    .keyName(entry.keyName)
                    .maskedKey(aesUtil.maskKey(request.getApiKey()))
                    .build();

        } catch (Exception e) {
            throw new BadRequestException("Failed to encrypt API key: " + e.getMessage());
        }
    }

    @Override
    public List<AIKeyResponse> getAllKeys() {
        return readSecrets().stream()
                .map(secret -> {
                    String maskedKey;
                    try {
                        String decrypted = aesUtil.decrypt(secret.encryptedKey);
                        maskedKey = aesUtil.maskKey(decrypted);
                    } catch (Exception e) {
                        maskedKey = "****";
                    }
                    return AIKeyResponse.builder()
                            .id(secret.id)
                            .keyName(secret.keyName)
                            .maskedKey(maskedKey)
                            .build();
                })
                .collect(Collectors.toList());
    }

    @Override
    public void deleteKey(Long id) {
        List<SecretEntry> secrets = readSecrets();
        boolean removed = secrets.removeIf(s -> s.id.equals(id));
        if (!removed) {
            throw new ResourceNotFoundException("AIKey", "id", id);
        }
        writeSecrets(secrets);
    }

    @Override
    public String getDecryptedKey(String keyName) {
        SecretEntry secret = readSecrets().stream()
                .filter(s -> s.keyName.equals(keyName))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("AIKey", "keyName", keyName));
        try {
            return aesUtil.decrypt(secret.encryptedKey);
        } catch (Exception e) {
            throw new BadRequestException("Failed to decrypt API key: " + e.getMessage());
        }
    }
}

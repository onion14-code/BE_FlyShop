package com.example.demo.service.impl;

import com.example.demo.dto.response.ChatResponse;
import com.example.demo.dto.response.ProductResponse;
import com.example.demo.entity.ChatMessage;
import com.example.demo.entity.Product;
import com.example.demo.entity.User;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.repository.ChatMessageRepository;
import com.example.demo.repository.ProductRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.AIProviderClient;
import com.example.demo.service.ChatService;
import com.example.demo.util.DtoMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    private final ChatMessageRepository chatMessageRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    
    // Abstracted AI Provider Client instead of tight-coupled GeminiService
    private final AIProviderClient aiProviderClient;
    private final PromptBuilder promptBuilder;

    @Override
    public ChatResponse sendMessage(Long userId, String message) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        // 1. Context extraction (Products & History)
        String keyword = extractKeyword(message);
        List<Product> matchedProducts = productRepository.findByNameContainingIgnoreCase(keyword);
        String productContext = buildProductContextStr(matchedProducts);

        List<ChatMessage> history = chatMessageRepository.findByUserOrderByCreatedAtDesc(user);
        // Reverse because they come sorted by newest first, but we want chronological order for the prompt
        history = reverseHistory(history); 

        // 2. Build explicit, rich AI prompt
        String formattedPrompt = promptBuilder.buildPrompt(message, history, productContext);

        // 3. AI call
        log.info("Generating AI response for User {}", userId);
        String aiReply = aiProviderClient.generateResponse(formattedPrompt);

        // 4. Save history standardized
        ChatMessage chatMessage = ChatMessage.builder()
                .user(user)
                .content(message)       // User message
                .response(aiReply)      // Assistant message
                .build();
        chatMessageRepository.save(chatMessage);

        // 5. Build dynamic suggestions strictly from our DB mapping
        List<ProductResponse> suggestedProducts = matchedProducts.stream()
                .limit(5)
                .map(DtoMapper::toProductResponse)
                .collect(Collectors.toList());

        return ChatResponse.builder()
                .userMessage(message)
                .reply(aiReply)
                .suggestedProducts(suggestedProducts)
                .timestamp(chatMessage.getCreatedAt())
                .build();
    }

    @Override
    public List<ChatResponse> getHistory(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        return chatMessageRepository.findByUserOrderByCreatedAtDesc(user)
                .stream()
                .map(msg -> ChatResponse.builder()
                        .userMessage(msg.getContent())
                        .reply(msg.getResponse())
                        .timestamp(msg.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    private String buildProductContextStr(List<Product> products) {
        if (products.isEmpty()) return "";
        return products.stream()
                .limit(5)
                .map(p -> "- " + p.getName() + " (Price: $" + p.getPrice() + ", Stock: " + p.getQuantity() + ") - " + p.getDescription())
                .collect(Collectors.joining("\n"));
    }

    private List<ChatMessage> reverseHistory(List<ChatMessage> descList) {
        int size = descList.size();
        java.util.List<ChatMessage> ascList = new java.util.ArrayList<>(size);
        for (int i = size - 1; i >= 0; i--) {
            ascList.add(descList.get(i));
        }
        return ascList;
    }

    private String extractKeyword(String message) {
        String[] words = message.split("\\s+");
        String longest = "";
        for (String word : words) {
            String cleaned = word.replaceAll("[^a-zA-Z0-9]", "");
            if (cleaned.length() > longest.length()) {
                longest = cleaned;
            }
        }
        return longest;
    }
}

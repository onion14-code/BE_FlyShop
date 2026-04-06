package com.example.demo.service.impl;

import com.example.demo.entity.ChatMessage;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;

@Component
public class PromptBuilder {

    private static final String SYSTEM_PROMPT = """
            You are a helpful, professional sales assistant for an e-commerce store.
            Your goal is to help customers find products, answer questions, and provide recommendations.
            Keep your responses concise, friendly, and formatted nicely in Markdown if appropriate.
            Do not provide information outside of your role as a sales assistant.
            """;

    public String buildPrompt(String userMessage, List<ChatMessage> history, String productContext) {
        StringBuilder prompt = new StringBuilder();
        
        // 1. System Instructions
        prompt.append("--- SYSTEM INSTRUCTIONS ---\n");
        prompt.append(SYSTEM_PROMPT).append("\n\n");

        // 2. Product Context (if any)
        if (StringUtils.hasText(productContext)) {
            prompt.append("--- CURRENT PRODUCT CONTEXT ---\n");
            prompt.append("Available products matching user intent:\n");
            prompt.append(productContext).append("\n\n");
        }

        // 3. Chat History
        if (history != null && !history.isEmpty()) {
            prompt.append("--- CHAT HISTORY ---\n");
            // Only take the last 5 messages to avoid token limit overflow
            int startIdx = Math.max(0, history.size() - 5);
            for (int i = startIdx; i < history.size(); i++) {
                ChatMessage msg = history.get(i);
                prompt.append("Customer: ").append(msg.getContent()).append("\n");
                prompt.append("Assistant: ").append(msg.getResponse()).append("\n");
            }
            prompt.append("\n");
        }

        // 4. Current User Message
        prompt.append("--- NEW CUSTOMER MESSAGE ---\n");
        prompt.append("Customer: ").append(userMessage).append("\n");
        prompt.append("Assistant: ");

        return prompt.toString();
    }
}

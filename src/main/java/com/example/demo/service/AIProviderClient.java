package com.example.demo.service;

public interface AIProviderClient {
    
    /**
     * Generate response from the AI provider
     * @param prompt The complete constructed prompt 
     * @return The AI generated text
     */
    String generateResponse(String prompt);
}

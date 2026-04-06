package com.example.demo.service.impl;

import com.example.demo.exception.AIException;
import com.example.demo.service.AIKeyService;
import com.example.demo.service.AIProviderClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class GeminiServiceImpl implements AIProviderClient {

    private static final String GEMINI_API_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent";

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);
    private static final Duration RETRY_FIRST_BACKOFF = Duration.ofSeconds(2);
    private static final Duration RETRY_MAX_BACKOFF = Duration.ofSeconds(10);
    private static final int MAX_RETRY_COUNT = 2;

    private final AIKeyService aiKeyService;
    private final WebClient.Builder webClientBuilder;

    @Override
    public String generateResponse(String prompt) {
        String apiKey = getApiKey();

        Map<String, Object> requestBody = buildRequestBody(prompt);

        try {
            log.info("Sending request to Gemini API. Prompt length={}", prompt.length());

            Map<String, Object> response = webClientBuilder.build()
                    .post()
                    .uri(GEMINI_API_URL)
                    .header("x-goog-api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .bodyValue(requestBody)
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, clientResponse ->
                            clientResponse.bodyToMono(String.class)
                                    .defaultIfEmpty("")
                                    .flatMap(errorBody -> {
                                        int status = clientResponse.statusCode().value();
                                        log.warn("Gemini API returned 4xx. status={}, body={}", status, errorBody);

                                        if (status == 429) {
                                            return Mono.error(new AIException("Gemini API rate limit exceeded."));
                                        }

                                        return Mono.error(new AIException("Gemini API client error: " + status));
                                    })
                    )
                    .onStatus(HttpStatusCode::is5xxServerError, clientResponse ->
                            clientResponse.bodyToMono(String.class)
                                    .defaultIfEmpty("")
                                    .flatMap(errorBody -> {
                                        int status = clientResponse.statusCode().value();
                                        log.error("Gemini API returned 5xx. status={}, body={}", status, errorBody);
                                        return Mono.error(new AIException("Gemini API server error: " + status));
                                    })
                    )
                    .bodyToMono(new org.springframework.core.ParameterizedTypeReference<Map<String, Object>>() {})
                    .timeout(REQUEST_TIMEOUT)
                    .retryWhen(
                            Retry.backoff(MAX_RETRY_COUNT, RETRY_FIRST_BACKOFF)
                                    .maxBackoff(RETRY_MAX_BACKOFF)
                                    .filter(this::isRetryableException)
                                    .doBeforeRetry(retrySignal ->
                                            log.warn(
                                                    "Retrying Gemini API call. attempt={}, reason={}",
                                                    retrySignal.totalRetries() + 1,
                                                    retrySignal.failure().getMessage()
                                            )
                                    )
                    )
                    .block();

            return parseGeminiResponse(response);

        } catch (AIException e) {
            log.error("Gemini API business failure: {}", e.getMessage(), e);
            return buildFallbackMessage(e);
        } catch (WebClientResponseException e) {
            log.error("Gemini API HTTP failure. status={}, body={}", e.getStatusCode().value(), e.getResponseBodyAsString(), e);
            return "Xin lỗi, hệ thống AI đang tạm thời quá tải. Vui lòng thử lại sau ít phút.";
        } catch (Exception e) {
            log.error("Gemini API call failed unexpectedly", e);
            return "Xin lỗi, tôi hiện tại chưa thể trả lời ngay lúc này. Vui lòng thử lại sau.";
        }
    }

    private String getApiKey() {
        try {
            return aiKeyService.getDecryptedKey("gemini");
        } catch (Exception e) {
            log.error("AIProvider configuration error. Key missing or decryption failed.", e);
            throw new AIException("AI Service is currently unavailable. Please contact the administrator.");
        }
    }

    private Map<String, Object> buildRequestBody(String prompt) {
        return Map.of(
                "contents", List.of(
                        Map.of("parts", List.of(
                                Map.of("text", prompt)
                        ))
                )
        );
    }

    private boolean isRetryableException(Throwable throwable) {
        if (throwable instanceof AIException aiException) {
            String message = aiException.getMessage();
            return message != null && (
                    message.contains("rate limit") ||
                            message.contains("server error")
            );
        }

        if (throwable instanceof WebClientResponseException webClientResponseException) {
            int status = webClientResponseException.getStatusCode().value();
            return status == 429 || status >= 500;
        }

        return false;
    }

    @SuppressWarnings("unchecked")
    private String parseGeminiResponse(Map<String, Object> response) {
        if (response == null) {
            log.warn("Gemini API response is null.");
            return "Xin lỗi, hệ thống AI không thể trả lời câu hỏi của bạn lúc này.";
        }

        Object candidatesObj = response.get("candidates");
        if (!(candidatesObj instanceof List<?> candidates) || candidates.isEmpty()) {
            log.warn("Gemini API response does not contain candidates. response={}", response);
            return "Xin lỗi, hệ thống AI không thể trả lời câu hỏi của bạn lúc này.";
        }

        Object firstCandidateObj = candidates.get(0);
        if (!(firstCandidateObj instanceof Map<?, ?> firstCandidateMap)) {
            log.warn("Gemini API candidate format is invalid. response={}", response);
            return "Xin lỗi, hệ thống AI không thể trả lời câu hỏi của bạn lúc này.";
        }

        Object contentObj = firstCandidateMap.get("content");
        if (!(contentObj instanceof Map<?, ?> contentMap)) {
            log.warn("Gemini API content format is invalid. response={}", response);
            return "Xin lỗi, hệ thống AI không thể trả lời câu hỏi của bạn lúc này.";
        }

        Object partsObj = contentMap.get("parts");
        if (!(partsObj instanceof List<?> parts) || parts.isEmpty()) {
            log.warn("Gemini API parts format is invalid. response={}", response);
            return "Xin lỗi, hệ thống AI không thể trả lời câu hỏi của bạn lúc này.";
        }

        Object firstPartObj = parts.get(0);
        if (!(firstPartObj instanceof Map<?, ?> firstPartMap)) {
            log.warn("Gemini API first part format is invalid. response={}", response);
            return "Xin lỗi, hệ thống AI không thể trả lời câu hỏi của bạn lúc này.";
        }

        Object textObj = firstPartMap.get("text");
        if (textObj instanceof String text && !text.isBlank()) {
            return text;
        }

        log.warn("Gemini API returned empty text. response={}", response);
        return "Xin lỗi, hệ thống AI không thể trả lời câu hỏi của bạn lúc này.";
    }

    private String buildFallbackMessage(AIException e) {
        String message = e.getMessage();
        if (message == null) {
            return "Xin lỗi, hệ thống AI đang tạm thời gián đoạn. Vui lòng thử lại sau.";
        }

        if (message.contains("rate limit")) {
            return "Xin lỗi, hệ thống AI đang bận do có quá nhiều yêu cầu cùng lúc. Vui lòng thử lại sau ít giây.";
        }

        if (message.contains("server error")) {
            return "Xin lỗi, hệ thống AI đang gặp sự cố tạm thời. Vui lòng thử lại sau.";
        }

        return "Xin lỗi, hệ thống AI hiện chưa sẵn sàng để trả lời. Vui lòng thử lại sau.";
    }
}
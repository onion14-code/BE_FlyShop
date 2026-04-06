package com.example.demo.util;

import java.text.Normalizer;
import java.util.Locale;

public final class CacheKeyUtil {

    private CacheKeyUtil() {
    }

    public static String normalizeQuestion(String input) {
        if (input == null) {
            return "";
        }

        String normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim()
                .replaceAll("\\s+", " ");

        normalized = normalized.replaceAll("[^a-z0-9\\s]", "");
        return normalized;
    }

    public static String buildChatKey(Long userId, String question) {
        return "chat:" + userId + ":" + normalizeQuestion(question);
    }

    public static String buildRecommendKey(Long userId, String date) {
        return "recommend:" + userId + ":" + date;
    }
}
package com.booktalk.note.client;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.yml의 booktalk.gemini. 키는 .env.local의 GEMINI_API_KEY이고 서버에서만 읽는다.
 * 키가 비어 있어도 서버는 뜨고, 재독 가이드 생성만 502 AI_API_ERROR로 막힌다.
 */
@ConfigurationProperties(prefix = "booktalk.gemini")
public record GeminiProperties(String apiKey, String baseUrl, String model, int maxOutputTokens,
                               Duration connectTimeout, Duration readTimeout) {

    public boolean hasKey() {
        return apiKey != null && !apiKey.isBlank();
    }
}

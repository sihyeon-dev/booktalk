package com.booktalk.book.client;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml의 booktalk.kakao (키는 .env.local의 KAKAO_REST_API_KEY, 서버에서만 읽음). */
@ConfigurationProperties(prefix = "booktalk.kakao")
public record KakaoProperties(String restApiKey, String baseUrl, Duration connectTimeout, Duration readTimeout) {
}

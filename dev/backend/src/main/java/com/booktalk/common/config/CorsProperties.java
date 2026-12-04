package com.booktalk.common.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.yml의 booktalk.cors. 개발은 Vite(5173)를 허용한다. REST와 WebSocket(/ws)이 같은 목록을 쓴다.
 * 배포(docker compose)는 접속 주소를 환경변수 BOOKTALK_CORS_ALLOWED_ORIGINS로 더한다(예: https://*.trycloudflare.com).
 */
@ConfigurationProperties(prefix = "booktalk.cors")
public record CorsProperties(List<String> allowedOrigins) {
}

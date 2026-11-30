package com.booktalk.common.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml의 booktalk.cors. 개발은 Vite(5173), 배포하면 배포 프론트 주소를 더한다. */
@ConfigurationProperties(prefix = "booktalk.cors")
public record CorsProperties(List<String> allowedOrigins) {
}

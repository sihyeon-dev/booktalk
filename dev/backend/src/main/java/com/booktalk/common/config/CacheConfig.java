package com.booktalk.common.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * 서버 메모리 캐시(Caffeine). 캐시 이름·크기·유지 시간은 application.yml spring.cache.
 * Redis를 두지 않는 이유는 개발_적용_가이드.md 1장(서버 한 대).
 */
@Configuration
@EnableCaching
public class CacheConfig {
}

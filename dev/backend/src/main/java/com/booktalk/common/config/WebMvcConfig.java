package com.booktalk.common.config;

import com.booktalk.common.interceptor.SearchRateLimitInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 인터셉터 등록 (개발_적용_가이드.md 4장). 경로 하나에만 거는 일은 필터가 아니라 인터셉터에 둔다. */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final SearchRateLimitInterceptor searchRateLimitInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(searchRateLimitInterceptor).addPathPatterns("/api/books/search");
    }
}

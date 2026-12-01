package com.booktalk.common.storage;

import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 업로드 폴더를 {@code /files/**} 정적 리소스로 제공한다(architecture.md 6장). 권한은 SecurityConfig의
 * {@code GET /files/**} permitAll. 파일 이름이 UUID라 내용이 바뀌지 않으므로(바꾸면 새 이름) 오래 캐시해도 된다.
 * Spring의 정적 리소스 처리는 {@code ..} 등 저장 폴더 밖을 가리키는 경로를 거절한다.
 */
@Configuration
@RequiredArgsConstructor
public class FileStorageWebConfig implements WebMvcConfigurer {

    private final LocalFileStorage localFileStorage;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler(LocalFileStorage.URL_PREFIX + "**")
                .addResourceLocations(localFileStorage.root().toUri().toString())
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic());
    }
}

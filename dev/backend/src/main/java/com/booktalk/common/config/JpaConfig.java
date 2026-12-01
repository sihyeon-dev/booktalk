package com.booktalk.common.config;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/** created_at·updated_at 자동 기록. 메인 클래스와 분리해 웹 계층 테스트에서 JPA 없이도 뜨게 한다. */
@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "dbPrecisionDateTimeProvider")
public class JpaConfig {

    /**
     * 기록 시각을 DB 칼럼(DATETIME(6), 마이크로초)에 맞춰 자른다. 자르지 않으면 저장 직후 메모리의 값(윈도우는 100나노초 단위)과
     * DB에서 다시 읽은 값이 달라, 실시간으로 보낸 메시지와 REST로 다시 불러온 같은 메시지의 createdAt이 어긋난다(2026-12-01).
     */
    @Bean
    public DateTimeProvider dbPrecisionDateTimeProvider() {
        return () -> Optional.of(now());
    }

    /** 엔티티 밖에서 시각을 직접 넣을 때(참여자 입장·나간 시각 등)도 같은 정밀도를 쓴다. */
    public static LocalDateTime now() {
        return LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
    }
}

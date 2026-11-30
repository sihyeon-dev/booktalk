package com.booktalk.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/** created_at·updated_at 자동 기록. 메인 클래스와 분리해 웹 계층 테스트에서 JPA 없이도 뜨게 한다. */
@Configuration
@EnableJpaAuditing
public class JpaConfig {
}

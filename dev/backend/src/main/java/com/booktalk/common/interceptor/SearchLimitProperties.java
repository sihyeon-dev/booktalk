package com.booktalk.common.interceptor;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml의 booktalk.book.search-limit. 값은 (제안), 개발_적용_가이드.md 4장. */
@ConfigurationProperties(prefix = "booktalk.book.search-limit")
public record SearchLimitProperties(int guestPerMinute, int guestPerDay, int memberPerMinute, int memberPerDay) {
}

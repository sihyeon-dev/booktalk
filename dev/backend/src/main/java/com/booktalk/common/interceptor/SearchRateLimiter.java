package com.booktalk.common.interceptor;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 책 검색 호출 횟수 세기 (개발_적용_가이드.md 4장). 1분 창과 하루 창을 따로 센다.
 *
 * <p>고정 창 방식: 처음 호출한 시각부터 1분(하루) 동안 센 뒤 기록이 사라진다. 기록은 Caffeine에 두어 개수와 시간이
 * 정해져 있어 메모리가 무한히 늘지 않는다. 카운터는 get(없으면 만들기)으로만 꺼내므로 다시 호출해도 만료 시각이
 * 밀리지 않는다(compute·put을 쓰면 쓰기로 보아 만료가 계속 늘어난다).
 */
@Component
public class SearchRateLimiter {

    private static final int MAX_KEYS = 100_000;

    private final SearchLimitProperties properties;
    private final Cache<String, AtomicInteger> perMinute;
    private final Cache<String, AtomicInteger> perDay;

    @Autowired
    public SearchRateLimiter(SearchLimitProperties properties) {
        this(properties, Ticker.systemTicker());
    }

    /** 테스트에서 시간을 움직이려고 Ticker를 받는다. */
    SearchRateLimiter(SearchLimitProperties properties, Ticker ticker) {
        this.properties = properties;
        this.perMinute = window(Duration.ofMinutes(1), ticker);
        this.perDay = window(Duration.ofDays(1), ticker);
    }

    /**
     * 이번 호출을 세고, 허용되면 true.
     *
     * @param key      회원이면 "member:{id}", 비회원이면 "ip:{주소}"
     * @param isMember 회원이면 회원 한도, 아니면 비회원 한도
     */
    public boolean tryAcquire(String key, boolean isMember) {
        int minuteLimit = isMember ? properties.memberPerMinute() : properties.guestPerMinute();
        int dayLimit = isMember ? properties.memberPerDay() : properties.guestPerDay();
        int minuteCount = perMinute.get(key, k -> new AtomicInteger()).incrementAndGet();
        int dayCount = perDay.get(key, k -> new AtomicInteger()).incrementAndGet();
        return minuteCount <= minuteLimit && dayCount <= dayLimit;
    }

    private static Cache<String, AtomicInteger> window(Duration length, Ticker ticker) {
        return Caffeine.newBuilder()
                .maximumSize(MAX_KEYS)
                .expireAfterWrite(length)
                .ticker(ticker)
                .build();
    }
}

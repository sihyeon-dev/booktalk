package com.booktalk.note.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/**
 * 재독 가이드 생성 횟수 세기. 책 검색 호출 제한(SearchRateLimiter)과 같은 고정 창 방식으로,
 * 처음 만든 시각부터 하루 동안 센다. 실패한 시도도 AI를 부른 것이므로 센다.
 * 서버 메모리에만 두므로 서버를 다시 켜면 0부터 다시 센다(서버 한 대 기준).
 */
@Component
public class RereadGuideRateLimiter {

    private static final String TOTAL_KEY = "total";

    private final RereadGuideLimitProperties properties;
    private final Cache<String, AtomicInteger> perDay = Caffeine.newBuilder()
            .maximumSize(100_000)
            .expireAfterWrite(Duration.ofDays(1))
            .build();

    public RereadGuideRateLimiter(RereadGuideLimitProperties properties) {
        this.properties = properties;
    }

    /** 회원 한도를 넘으면 MEMBER, 서버 전체 한도를 넘으면 TOTAL, 아니면 OK. 넘은 시도는 세지 않는다. */
    public Result tryAcquire(Long memberId) {
        AtomicInteger member = perDay.get("member:" + memberId, k -> new AtomicInteger());
        if (member.incrementAndGet() > properties.memberPerDay()) {
            member.decrementAndGet();
            return Result.MEMBER;
        }
        AtomicInteger total = perDay.get(TOTAL_KEY, k -> new AtomicInteger());
        if (total.incrementAndGet() > properties.totalPerDay()) {
            total.decrementAndGet();
            member.decrementAndGet();
            return Result.TOTAL;
        }
        return Result.OK;
    }

    public enum Result { OK, MEMBER, TOTAL }
}

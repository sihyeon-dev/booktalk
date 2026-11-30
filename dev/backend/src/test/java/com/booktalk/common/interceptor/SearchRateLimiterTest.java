package com.booktalk.common.interceptor;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class SearchRateLimiterTest {

    private final AtomicLong nanos = new AtomicLong();
    private final SearchRateLimiter limiter =
            new SearchRateLimiter(new SearchLimitProperties(3, 5, 4, 100), nanos::get);

    @Test
    void 비회원은_1분_한도를_넘으면_거절되고_1분이_지나면_다시_된다() {
        assertThat(limiter.tryAcquire("ip:1.1.1.1", false)).isTrue();
        assertThat(limiter.tryAcquire("ip:1.1.1.1", false)).isTrue();
        assertThat(limiter.tryAcquire("ip:1.1.1.1", false)).isTrue();
        assertThat(limiter.tryAcquire("ip:1.1.1.1", false)).isFalse();

        nanos.addAndGet(Duration.ofSeconds(61).toNanos());

        assertThat(limiter.tryAcquire("ip:1.1.1.1", false)).isTrue();
    }

    @Test
    void 계속_호출해도_1분_창이_뒤로_밀리지_않는다() {
        for (int i = 0; i < 3; i++) {
            limiter.tryAcquire("ip:2.2.2.2", false);
        }
        nanos.addAndGet(Duration.ofSeconds(50).toNanos());
        assertThat(limiter.tryAcquire("ip:2.2.2.2", false)).isFalse();   // 같은 창

        nanos.addAndGet(Duration.ofSeconds(11).toNanos());                 // 처음 호출 후 61초
        assertThat(limiter.tryAcquire("ip:2.2.2.2", false)).isTrue();
    }

    @Test
    void 하루_한도는_1분이_지나도_남는다() {
        for (int i = 0; i < 5; i++) {
            if (i == 3) {
                nanos.addAndGet(Duration.ofSeconds(61).toNanos());
            }
            assertThat(limiter.tryAcquire("ip:3.3.3.3", false)).isTrue();
        }
        nanos.addAndGet(Duration.ofSeconds(61).toNanos());

        assertThat(limiter.tryAcquire("ip:3.3.3.3", false)).isFalse();
    }

    @Test
    void 회원은_회원_한도를_쓰고_사람마다_따로_센다() {
        for (int i = 0; i < 4; i++) {
            assertThat(limiter.tryAcquire("member:1", true)).isTrue();
        }
        assertThat(limiter.tryAcquire("member:1", true)).isFalse();
        assertThat(limiter.tryAcquire("member:2", true)).isTrue();
    }
}

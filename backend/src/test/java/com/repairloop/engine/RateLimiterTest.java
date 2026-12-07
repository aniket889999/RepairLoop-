package com.repairloop.engine;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.repairloop.common.ApiException;
import com.repairloop.security.RateLimiter;
import com.repairloop.security.RateLimiterTestSupport;

class RateLimiterTest {

    @Test
    void blocksAfterLimitAndRecoversWhenWindowPasses() {
        var clock = new RateLimiterTestSupport.MutableClock(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        RateLimiter limiter = RateLimiterTestSupport.create(clock);
        Duration window = Duration.ofMinutes(5);
        for (int i = 0; i < 3; i++) {
            limiter.check("login:1.2.3.4", 3, window);
        }
        assertThatThrownBy(() -> limiter.check("login:1.2.3.4", 3, window))
                .isInstanceOf(ApiException.class).hasMessageContaining("Too many attempts");
        // other clients are unaffected
        assertThatCode(() -> limiter.check("login:5.6.7.8", 3, window)).doesNotThrowAnyException();
        clock.advance(Duration.ofMinutes(5).plusSeconds(1));
        assertThatCode(() -> limiter.check("login:1.2.3.4", 3, window)).doesNotThrowAnyException();
    }
}

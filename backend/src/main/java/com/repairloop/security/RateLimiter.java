package com.repairloop.security;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.repairloop.common.ApiException;

/**
 * Sliding-window rate limiter keyed by an arbitrary string (for example "login:" + client IP).
 * State is kept in memory on each API instance; account lockout, which is stored in the
 * database, protects individual accounts across instances.
 */
@Component
public class RateLimiter {

    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final Clock clock;

    public RateLimiter() {
        this(Clock.systemUTC());
    }

    RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Records an attempt, or throws 429 Too Many Requests if the key used up its allowance. */
    public void check(String key, int limit, Duration window) {
        long now = clock.millis();
        long from = now - window.toMillis();
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst() <= from) {
                q.pollFirst();
            }
            if (q.size() >= limit) {
                long retry = Math.max(1, (q.peekFirst() + window.toMillis() - now) / 1000);
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                        "Too many attempts. Try again in " + Math.max(1, (retry + 59) / 60) + " minute(s).");
            }
            q.addLast(now);
        }
    }

    /** Drops idle keys so memory stays bounded. */
    @Scheduled(fixedDelay = 600_000)
    void evictIdle() {
        long cutoff = clock.millis() - Duration.ofHours(1).toMillis();
        hits.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                return e.getValue().isEmpty() || e.getValue().peekLast() < cutoff;
            }
        });
    }
}

package com.repairloop.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/** Gives tests access to the package-private clock constructor. */
public final class RateLimiterTestSupport {

    private RateLimiterTestSupport() {
    }

    public static RateLimiter create(Clock clock) {
        return new RateLimiter(clock);
    }

    public static final class MutableClock extends Clock {
        private Instant now;
        private final ZoneId zone;

        public MutableClock(Instant now, ZoneId zone) {
            this.now = now;
            this.zone = zone;
        }

        public void advance(Duration d) {
            now = now.plus(d);
        }

        @Override public ZoneId getZone() { return zone; }
        @Override public Clock withZone(ZoneId z) { return new MutableClock(now, z); }
        @Override public Instant instant() { return now; }
    }
}

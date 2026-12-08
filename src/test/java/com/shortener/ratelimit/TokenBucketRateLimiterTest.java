package com.shortener.ratelimit;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class TokenBucketRateLimiterTest {

    private static class MutableClock extends Clock {
        private final AtomicLong millis;

        MutableClock(long initialMillis) {
            this.millis = new AtomicLong(initialMillis);
        }

        void advanceMillis(long delta) {
            millis.addAndGet(delta);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(millis.get());
        }

        @Override
        public long millis() {
            return millis.get();
        }
    }

    @Test
    void allowsUpToCapacityThenRejects() {
        MutableClock clock = new MutableClock(1_000_000L);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(3, 1.0, clock);

        assertTrue(limiter.allowRequest("192.168.1.1"));
        assertTrue(limiter.allowRequest("192.168.1.1"));
        assertTrue(limiter.allowRequest("192.168.1.1"));
        assertFalse(limiter.allowRequest("192.168.1.1"));
    }

    @Test
    void refillsTokensOverTime() {
        MutableClock clock = new MutableClock(1_000_000L);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(2, 1.0, clock);

        assertTrue(limiter.allowRequest("10.0.0.1"));
        assertTrue(limiter.allowRequest("10.0.0.1"));
        assertFalse(limiter.allowRequest("10.0.0.1"));

        clock.advanceMillis(1000L); // +1 token
        assertTrue(limiter.allowRequest("10.0.0.1"));
        assertFalse(limiter.allowRequest("10.0.0.1"));
    }

    @Test
    void isolatesClientsByIp() {
        MutableClock clock = new MutableClock(1_000_000L);
        TokenBucketRateLimiter limiter = new TokenBucketRateLimiter(1, 1.0, clock);

        assertTrue(limiter.allowRequest("1.1.1.1"));
        assertFalse(limiter.allowRequest("1.1.1.1"));
        assertTrue(limiter.allowRequest("2.2.2.2"));
    }
}

package com.shortener.ratelimit;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * In-memory Token Bucket rate limiter per client key (e.g., IP address).
 * Refills tokens lazily based on elapsed time, running in O(1) time per request.
 */
public class TokenBucketRateLimiter implements RateLimiter {

    private static final class Bucket {
        double tokens;
        long lastRefillNanos;

        Bucket(double initialTokens, long nowNanos) {
            this.tokens = initialTokens;
            this.lastRefillNanos = nowNanos;
        }
    }

    private final double capacity;
    private final double refillTokensPerSecond;
    private final Clock clock;
    private final ConcurrentMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public TokenBucketRateLimiter(double capacity, double refillTokensPerSecond) {
        this(capacity, refillTokensPerSecond, Clock.systemUTC());
    }

    public TokenBucketRateLimiter(double capacity, double refillTokensPerSecond, Clock clock) {
        if (capacity <= 0 || refillTokensPerSecond <= 0) {
            throw new IllegalArgumentException("Capacity and refill rate must be positive");
        }
        this.capacity = capacity;
        this.refillTokensPerSecond = refillTokensPerSecond;
        this.clock = clock;
    }

    @Override
    public boolean allowRequest(String clientKey) {
        if (clientKey == null || clientKey.isBlank()) {
            return false;
        }

        long nowNanos = clock.millis() * 1_000_000L;
        Bucket bucket = buckets.computeIfAbsent(clientKey, k -> new Bucket(capacity, nowNanos));

        synchronized (bucket) {
            refill(bucket, nowNanos);
            if (bucket.tokens >= 1.0) {
                bucket.tokens -= 1.0;
                return true;
            }
            return false;
        }
    }

    private void refill(Bucket bucket, long nowNanos) {
        long elapsedNanos = nowNanos - bucket.lastRefillNanos;
        if (elapsedNanos <= 0) {
            return;
        }
        double tokensToAdd = (elapsedNanos / 1_000_000_000.0) * refillTokensPerSecond;
        bucket.tokens = Math.min(capacity, bucket.tokens + tokensToAdd);
        bucket.lastRefillNanos = nowNanos;
    }
}

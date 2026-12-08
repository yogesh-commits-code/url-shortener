package com.shortener.ratelimit;

/**
 * Strategy interface for per-client rate limiting.
 * Allows swapping in-memory Token Bucket for Redis-backed distributed rate limiting.
 */
public interface RateLimiter {

    boolean allowRequest(String clientKey);
}

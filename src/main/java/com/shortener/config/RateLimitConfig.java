package com.shortener.config;

import com.shortener.ratelimit.RateLimiter;
import com.shortener.ratelimit.TokenBucketRateLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RateLimitConfig {

    @Bean
    public RateLimiter rateLimiter(
            @Value("${app.rate-limit.capacity:20}") double capacity,
            @Value("${app.rate-limit.refill-tokens-per-second:5.0}") double refillTokensPerSecond) {
        return new TokenBucketRateLimiter(capacity, refillTokensPerSecond);
    }
}

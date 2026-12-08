package com.shortener.service;

import com.shortener.cache.LruCache;
import com.shortener.codegen.CodeGenerator;
import com.shortener.dto.CreateUrlRequest;
import com.shortener.dto.UrlResponse;
import com.shortener.dto.UrlStatsResponse;
import com.shortener.exception.DuplicateAliasException;
import com.shortener.exception.UrlExpiredException;
import com.shortener.exception.UrlNotFoundException;
import com.shortener.model.ShortUrl;
import com.shortener.repository.ShortUrlRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class UrlService {

    private static final String REDIS_KEY_PREFIX = "shorturl:";

    private final ShortUrlRepository repository;
    private final CodeGenerator codeGenerator;
    private final StringRedisTemplate redisTemplate;
    private final ClickTrackingService clickTrackingService;
    private final LruCache<String, String> l1Cache;
    private final String baseUrl;
    private final Duration redisTtl;

    public UrlService(
            ShortUrlRepository repository,
            CodeGenerator codeGenerator,
            StringRedisTemplate redisTemplate,
            ClickTrackingService clickTrackingService,
            @Value("${app.base-url:http://localhost:8080}") String baseUrl,
            @Value("${app.cache.l1-capacity:1000}") int l1Capacity,
            @Value("${app.cache.redis-ttl-seconds:3600}") long redisTtlSeconds) {
        this.repository = repository;
        this.codeGenerator = codeGenerator;
        this.redisTemplate = redisTemplate;
        this.clickTrackingService = clickTrackingService;
        this.l1Cache = new LruCache<>(l1Capacity);
        this.baseUrl = baseUrl;
        this.redisTtl = Duration.ofSeconds(redisTtlSeconds);
    }

    @Transactional
    public UrlResponse createShortUrl(CreateUrlRequest request) {
        String customAlias = request.customAlias();
        if (customAlias != null && !customAlias.isBlank()) {
            String trimmedAlias = customAlias.trim();
            if (repository.existsByShortCode(trimmedAlias)) {
                throw new DuplicateAliasException(trimmedAlias);
            }
            ShortUrl saved = repository.save(new ShortUrl(trimmedAlias, request.longUrl(), true, request.expiresAt()));
            cacheUrl(saved.getShortCode(), saved.getLongUrl(), saved.getExpiresAt());
            return toResponse(saved);
        }

        // Insert with a temporary unique placeholder to obtain the DB sequence ID, then encode to Base62
        String placeholder = "tmp-" + UUID.randomUUID().toString().substring(0, 12);
        ShortUrl entity = repository.save(new ShortUrl(placeholder, request.longUrl(), false, request.expiresAt()));
        String shortCode = codeGenerator.encode(entity.getId());
        entity.setShortCode(shortCode);
        ShortUrl saved = repository.save(entity);

        cacheUrl(saved.getShortCode(), saved.getLongUrl(), saved.getExpiresAt());
        return toResponse(saved);
    }

    public String resolveLongUrl(String shortCode) {
        // 1. Check L1 in-memory LRU cache
        Optional<String> l1Hit = l1Cache.get(shortCode);
        if (l1Hit.isPresent()) {
            clickTrackingService.recordClick(shortCode);
            return l1Hit.get();
        }

        // 2. Check L2 Redis cache
        String redisHit = redisTemplate.opsForValue().get(REDIS_KEY_PREFIX + shortCode);
        if (redisHit != null) {
            l1Cache.put(shortCode, redisHit);
            clickTrackingService.recordClick(shortCode);
            return redisHit;
        }

        // 3. Fallback to PostgreSQL
        ShortUrl entity = repository.findByShortCode(shortCode)
                .orElseThrow(() -> new UrlNotFoundException(shortCode));

        if (entity.isExpired()) {
            evictCaches(shortCode);
            throw new UrlExpiredException(shortCode);
        }

        cacheUrl(shortCode, entity.getLongUrl(), entity.getExpiresAt());
        clickTrackingService.recordClick(shortCode);
        return entity.getLongUrl();
    }

    @Transactional(readOnly = true)
    public UrlStatsResponse getStats(String shortCode) {
        ShortUrl entity = repository.findByShortCode(shortCode)
                .orElseThrow(() -> new UrlNotFoundException(shortCode));
        return new UrlStatsResponse(
                entity.getShortCode(),
                entity.getLongUrl(),
                entity.getClickCount(),
                entity.getCreatedAt(),
                entity.getLastAccessedAt(),
                entity.getExpiresAt()
        );
    }

    @Transactional
    public void deleteShortUrl(String shortCode) {
        long deleted = repository.deleteByShortCode(shortCode);
        if (deleted == 0) {
            throw new UrlNotFoundException(shortCode);
        }
        evictCaches(shortCode);
    }

    private void cacheUrl(String shortCode, String longUrl, Instant expiresAt) {
        l1Cache.put(shortCode, longUrl);
        Duration ttl = redisTtl;
        if (expiresAt != null) {
            Duration untilExpiry = Duration.between(Instant.now(), expiresAt);
            if (untilExpiry.isNegative() || untilExpiry.isZero()) {
                return;
            }
            if (untilExpiry.compareTo(ttl) < 0) {
                ttl = untilExpiry;
            }
        }
        redisTemplate.opsForValue().set(REDIS_KEY_PREFIX + shortCode, longUrl, ttl);
    }

    private void evictCaches(String shortCode) {
        l1Cache.evict(shortCode);
        redisTemplate.delete(REDIS_KEY_PREFIX + shortCode);
    }

    private UrlResponse toResponse(ShortUrl entity) {
        return new UrlResponse(
                entity.getShortCode(),
                baseUrl + "/" + entity.getShortCode(),
                entity.getLongUrl(),
                entity.getCreatedAt(),
                entity.getExpiresAt()
        );
    }
}

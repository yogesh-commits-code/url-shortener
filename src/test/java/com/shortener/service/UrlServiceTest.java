package com.shortener.service;

import com.shortener.codegen.CodeGenerator;
import com.shortener.dto.CreateUrlRequest;
import com.shortener.dto.UrlResponse;
import com.shortener.dto.UrlStatsResponse;
import com.shortener.exception.DuplicateAliasException;
import com.shortener.exception.UrlExpiredException;
import com.shortener.exception.UrlNotFoundException;
import com.shortener.model.ShortUrl;
import com.shortener.repository.ShortUrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.lang.reflect.Field;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UrlServiceTest {

    @Mock
    private ShortUrlRepository repository;

    @Mock
    private CodeGenerator codeGenerator;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private ClickTrackingService clickTrackingService;

    private UrlService urlService;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        urlService = new UrlService(
                repository,
                codeGenerator,
                redisTemplate,
                clickTrackingService,
                "http://localhost:8080",
                100,
                3600
        );
    }

    @Test
    void createShortUrlWithCustomAliasSuccess() {
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", "my-alias", null);
        when(repository.existsByShortCode("my-alias")).thenReturn(false);
        when(repository.save(any(ShortUrl.class))).thenAnswer(inv -> inv.getArgument(0));

        UrlResponse response = urlService.createShortUrl(request);

        assertEquals("my-alias", response.shortCode());
        assertEquals("http://localhost:8080/my-alias", response.shortUrl());
        verify(valueOperations).set(eq("shorturl:my-alias"), eq("https://example.com"), any(Duration.class));
    }

    @Test
    void createShortUrlDuplicateAliasThrows() {
        CreateUrlRequest request = new CreateUrlRequest("https://example.com", "taken", null);
        when(repository.existsByShortCode("taken")).thenReturn(true);

        assertThrows(DuplicateAliasException.class, () -> urlService.createShortUrl(request));
        verify(repository, never()).save(any());
    }

    @Test
    void resolveLongUrlHitsRedisAndPopulatesL1() {
        when(valueOperations.get("shorturl:abc")).thenReturn("https://example.com/redis");

        String result = urlService.resolveLongUrl("abc");
        assertEquals("https://example.com/redis", result);
        verify(clickTrackingService, times(1)).recordClick("abc");

        // Second call should hit L1 cache, not Redis
        String secondResult = urlService.resolveLongUrl("abc");
        assertEquals("https://example.com/redis", secondResult);
        verify(valueOperations, times(1)).get("shorturl:abc");
        verify(clickTrackingService, times(2)).recordClick("abc");
    }

    @Test
    void resolveLongUrlFallsBackToDatabase() {
        when(valueOperations.get("shorturl:db1")).thenReturn(null);
        ShortUrl entity = new ShortUrl("db1", "https://example.com/db", false, null);
        when(repository.findByShortCode("db1")).thenReturn(Optional.of(entity));

        String result = urlService.resolveLongUrl("db1");
        assertEquals("https://example.com/db", result);
        verify(valueOperations).set(eq("shorturl:db1"), eq("https://example.com/db"), any(Duration.class));
        verify(clickTrackingService).recordClick("db1");
    }

    @Test
    void resolveLongUrlThrowsWhenExpired() {
        when(valueOperations.get("shorturl:exp")).thenReturn(null);
        ShortUrl expired = new ShortUrl("exp", "https://example.com/exp", false, Instant.now().minusSeconds(60));
        when(repository.findByShortCode("exp")).thenReturn(Optional.of(expired));

        assertThrows(UrlExpiredException.class, () -> urlService.resolveLongUrl("exp"));
        verify(redisTemplate).delete("shorturl:exp");
    }

    @Test
    void resolveLongUrlThrowsWhenNotFound() {
        when(valueOperations.get("shorturl:missing")).thenReturn(null);
        when(repository.findByShortCode("missing")).thenReturn(Optional.empty());

        assertThrows(UrlNotFoundException.class, () -> urlService.resolveLongUrl("missing"));
    }

    @Test
    void getStatsReturnsEntityDetails() {
        ShortUrl entity = new ShortUrl("st1", "https://example.com", false, null);
        when(repository.findByShortCode("st1")).thenReturn(Optional.of(entity));

        UrlStatsResponse stats = urlService.getStats("st1");
        assertEquals("st1", stats.shortCode());
        assertEquals(0L, stats.clickCount());
    }

    @Test
    void deleteShortUrlEvictsCaches() {
        when(repository.deleteByShortCode("del1")).thenReturn(1L);

        urlService.deleteShortUrl("del1");

        verify(redisTemplate).delete("shorturl:del1");
    }

    @Test
    void deleteShortUrlThrowsWhenNotFound() {
        when(repository.deleteByShortCode("missing")).thenReturn(0L);

        assertThrows(UrlNotFoundException.class, () -> urlService.deleteShortUrl("missing"));
    }
}

package com.shortener.service;

import com.shortener.repository.ShortUrlRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Records click counts asynchronously so HTTP 302 redirects are not delayed by DB writes.
 */
@Service
public class ClickTrackingService {

    private final ShortUrlRepository repository;

    public ClickTrackingService(ShortUrlRepository repository) {
        this.repository = repository;
    }

    @Async
    @Transactional
    public void recordClick(String shortCode) {
        repository.incrementClickCount(shortCode, Instant.now());
    }
}

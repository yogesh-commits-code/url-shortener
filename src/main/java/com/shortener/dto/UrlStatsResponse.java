package com.shortener.dto;

import java.time.Instant;

public record UrlStatsResponse(
        String shortCode,
        String longUrl,
        long clickCount,
        Instant createdAt,
        Instant lastAccessedAt,
        Instant expiresAt
) {
}

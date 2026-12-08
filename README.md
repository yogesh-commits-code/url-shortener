# URL Shortener Service

A production-quality URL shortener built with **Java 21**, **Spring Boot 3**, **PostgreSQL (Flyway + JPA)**, **Redis**, **Docker**, and **Testcontainers**.

## Architecture

```mermaid
flowchart LR
    Client -->|HTTP| Filter[RateLimitFilter<br/>Token Bucket]
    Filter -->|429 if exceeded| Client
    Filter --> Controller[UrlController]
    Controller --> Service[UrlService]
    Service -->|1. L1 Hit| L1[In-Memory LruCache<br/>O&#40;1&#41; HashMap + DLL]
    Service -->|2. L2 Hit| Redis[(Redis Cache<br/>TTL + Eviction)]
    Service -->|3. L3 Fallback| DB[(PostgreSQL<br/>Flyway + JPA)]
    Service -.->|Async @Async| Clicks[ClickTrackingService]
    Clicks --> DB
```

## Quick Start (Docker Compose)

```bash
docker compose up --build
```

The service starts on `http://localhost:8080`.

## API Documentation

### 1. Create Short URL
```bash
curl -X POST http://localhost:8080/api/v1/urls \
  -H "Content-Type: application/json" \
  -d '{"longUrl": "https://www.amazon.com", "customAlias": "amz"}'
```

### 2. Redirect
```bash
curl -i http://localhost:8080/amz
# Returns HTTP 302 Found with Location: https://www.amazon.com
# Returns 404 Not Found if unknown, 410 Gone if expired
```

### 3. Get Stats
```bash
curl http://localhost:8080/api/v1/urls/amz/stats
```

### 4. Delete Short URL
```bash
curl -X DELETE http://localhost:8080/api/v1/urls/amz
```

## Core Algorithms & Complexity

| Component | Implementation | Time Complexity | Space Complexity |
| :--- | :--- | :--- | :--- |
| **Short Code** | Base62 encoding of DB sequence ID | $O(\log_{62} N)$ | $O(\log_{62} N)$ |
| **L1 Cache** | Custom `LruCache` (`HashMap` + Doubly Linked List) | $O(1)$ `get` / `put` / `evict` | $O(\text{capacity})$ |
| **Rate Limiter** | Per-IP `TokenBucketRateLimiter` | $O(1)$ per request | $O(\text{active IPs})$ |

## Key Design Decisions

1. **Base62 + Sequence ID vs. Hashing:** Encoding a monotonically increasing DB ID guarantees **zero collisions** without retry loops. (Trade-off: sequential IDs are predictable; in production, obfuscate with a Feistel cipher or XOR bitmask.)
2. **Multi-Tier Caching (L1 + L2):** Hot URLs are served from the in-memory `LruCache` (sub-millisecond), warm URLs from Redis, and cold URLs from PostgreSQL.
3. **Async Click Counting:** `ClickTrackingService` uses `@Async` so `GET /{code}` redirects never block on database `UPDATE`s.

## Scaling to Millions of Users

- **Distributed ID Generation:** Replace single-DB `BIGSERIAL` with a **Snowflake ID** generator or **range-based ID allocator** (e.g., ZooKeeper/etcd allocating 10k-ID blocks per app instance).
- **Database Sharding & Read Replicas:** Shard `short_urls` by `short_code` hash; route `GET /{code}` cache misses to read replicas.
- **Distributed Rate Limiting:** Swap `TokenBucketRateLimiter` (via the `RateLimiter` interface) for a **Redis Lua script** implementation.
- **CDN / Edge Caching:** Cache `302` redirects at CloudFront/Cloudflare for ultra-hot links.

## Load Testing

Run the k6 script against a running instance:
```bash
k6 run load-tests/k6-script.js
```

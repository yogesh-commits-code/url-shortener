package com.shortener.cache;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class LruCacheTest {

    @Test
    void putAndGetBasic() {
        LruCache<String, String> cache = new LruCache<>(2);
        cache.put("a", "https://example.com/a");
        cache.put("b", "https://example.com/b");

        assertEquals(Optional.of("https://example.com/a"), cache.get("a"));
        assertEquals(Optional.of("https://example.com/b"), cache.get("b"));
        assertEquals(2, cache.size());
    }

    @Test
    void evictsLeastRecentlyUsed() {
        LruCache<String, String> cache = new LruCache<>(2);
        cache.put("a", "1");
        cache.put("b", "2");
        // Access "a" so "b" becomes LRU
        cache.get("a");
        cache.put("c", "3");

        assertTrue(cache.get("b").isEmpty(), "b should have been evicted");
        assertEquals(Optional.of("1"), cache.get("a"));
        assertEquals(Optional.of("3"), cache.get("c"));
    }

    @Test
    void updateExistingKeyPromotesToMru() {
        LruCache<String, String> cache = new LruCache<>(2);
        cache.put("a", "1");
        cache.put("b", "2");
        cache.put("a", "1-updated");
        cache.put("c", "3");

        assertTrue(cache.get("b").isEmpty());
        assertEquals(Optional.of("1-updated"), cache.get("a"));
    }

    @Test
    void evictRemovesKey() {
        LruCache<String, String> cache = new LruCache<>(2);
        cache.put("a", "1");
        cache.evict("a");

        assertTrue(cache.get("a").isEmpty());
        assertEquals(0, cache.size());
    }

    @Test
    void invalidCapacityThrows() {
        assertThrows(IllegalArgumentException.class, () -> new LruCache<>(0));
        assertThrows(IllegalArgumentException.class, () -> new LruCache<>(-5));
    }
}

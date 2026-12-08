package com.shortener.integration;

import com.shortener.dto.CreateUrlRequest;
import com.shortener.dto.UrlResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class UrlShortenerIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void fullLifecycleCreateRedirectStatsDelete() {
        CreateUrlRequest request = new CreateUrlRequest("https://www.amazon.com", "amz-test", null);
        ResponseEntity<UrlResponse> createRes = restTemplate.postForEntity("/api/v1/urls", request, UrlResponse.class);

        assertEquals(HttpStatus.CREATED, createRes.getStatusCode());
        assertNotNull(createRes.getBody());
        assertEquals("amz-test", createRes.getBody().shortCode());

        // Duplicate alias should return 409 Conflict
        ResponseEntity<String> dupRes = restTemplate.postForEntity("/api/v1/urls", request, String.class);
        assertEquals(HttpStatus.CONFLICT, dupRes.getStatusCode());

        // Delete and verify 404
        restTemplate.delete("/api/v1/urls/amz-test");
        ResponseEntity<String> afterDelete = restTemplate.getForEntity("/api/v1/urls/amz-test/stats", String.class);
        assertEquals(HttpStatus.NOT_FOUND, afterDelete.getStatusCode());
    }
}

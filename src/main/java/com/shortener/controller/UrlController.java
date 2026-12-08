package com.shortener.controller;

import com.shortener.dto.CreateUrlRequest;
import com.shortener.dto.UrlResponse;
import com.shortener.dto.UrlStatsResponse;
import com.shortener.service.UrlService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
public class UrlController {

    private final UrlService urlService;

    public UrlController(UrlService urlService) {
        this.urlService = urlService;
    }

    @PostMapping("/api/v1/urls")
    public ResponseEntity<UrlResponse> createShortUrl(@Valid @RequestBody CreateUrlRequest request) {
        UrlResponse response = urlService.createShortUrl(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{code}")
    public ResponseEntity<Void> redirect(@PathVariable String code) {
        String longUrl = urlService.resolveLongUrl(code);
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, URI.create(longUrl).toString())
                .build();
    }

    @GetMapping("/api/v1/urls/{code}/stats")
    public ResponseEntity<UrlStatsResponse> getStats(@PathVariable String code) {
        return ResponseEntity.ok(urlService.getStats(code));
    }

    @DeleteMapping("/api/v1/urls/{code}")
    public ResponseEntity<Void> deleteShortUrl(@PathVariable String code) {
        urlService.deleteShortUrl(code);
        return ResponseEntity.noContent().build();
    }
}

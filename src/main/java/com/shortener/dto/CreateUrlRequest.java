package com.shortener.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;

import java.time.Instant;

public record CreateUrlRequest(
        @NotBlank(message = "longUrl is required")
        @URL(message = "longUrl must be a valid HTTP/HTTPS URL")
        String longUrl,

        @Size(min = 3, max = 16, message = "customAlias must be between 3 and 16 characters")
        @Pattern(regexp = "^[a-zA-Z0-9_-]*$", message = "customAlias can only contain alphanumeric characters, hyphens, and underscores")
        String customAlias,

        @Future(message = "expiresAt must be in the future")
        Instant expiresAt
) {
}

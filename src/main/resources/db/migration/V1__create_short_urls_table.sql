CREATE TABLE short_urls (
    id               BIGSERIAL PRIMARY KEY,
    short_code       VARCHAR(16) NOT NULL,
    long_url         TEXT NOT NULL,
    is_custom_alias  BOOLEAN NOT NULL DEFAULT FALSE,
    click_count      BIGINT NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at       TIMESTAMPTZ NULL,
    last_accessed_at TIMESTAMPTZ NULL,

    CONSTRAINT uq_short_urls_short_code UNIQUE (short_code)
);

CREATE INDEX idx_short_urls_expires_at ON short_urls (expires_at)
    WHERE expires_at IS NOT NULL;

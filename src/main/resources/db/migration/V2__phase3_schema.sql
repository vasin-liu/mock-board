-- V2: Phase 3 schema — drop (method, path) uniqueness and add global fallback settings (D-07, D-27/D-28).
-- Multi-rule endpoints with the same method+path are now allowed; priority + conditions distinguish them.
DROP INDEX IF EXISTS idx_mock_endpoint_method_path;

CREATE TABLE IF NOT EXISTS global_settings (
    id                    BIGINT       NOT NULL DEFAULT 1 PRIMARY KEY,
    fallback_status       INTEGER,
    fallback_body         TEXT,
    fallback_content_type VARCHAR(128),
    version               BIGINT       NOT NULL DEFAULT 0,
    updated_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

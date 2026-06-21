-- V1: mock_endpoint aggregate root (DATA-01/DATA-03).
-- jsonb document column carries the evolving MockConfig payload (D-02); top-level columns stay
-- stable and indexable. JSONB is a PostgreSQL native type; under H2 it is provided via the
-- INIT-time domain alias (CREATE DOMAIN JSONB AS JSON) so the same DDL runs on both engines.
CREATE TABLE mock_endpoint (
    id         UUID         NOT NULL PRIMARY KEY,
    method     VARCHAR(16)  NOT NULL,
    path       VARCHAR(512) NOT NULL,
    priority   INTEGER      NOT NULL DEFAULT 5,
    enabled    BOOLEAN      NOT NULL DEFAULT TRUE,
    config     JSONB        NOT NULL,
    version    BIGINT       NOT NULL DEFAULT 0,
    created_at TIMESTAMP    NOT NULL,
    updated_at TIMESTAMP    NOT NULL,
    updated_by VARCHAR(128)
);

CREATE UNIQUE INDEX idx_mock_endpoint_method_path ON mock_endpoint (method, path);
CREATE INDEX idx_mock_endpoint_enabled ON mock_endpoint (enabled);

-- Seed a single walking-skeleton endpoint so the GET /api/endpoints slice returns data end-to-end.
-- ${jsonFormat} is a Flyway placeholder that keeps this one script portable across engines without
-- forking the migration (Pitfall 2). H2 stores a bare string literal in a JSON column as an escaped
-- JSON *string* (Pitfall 4 double-escaping), so the SQL/JSON `FORMAT JSON` clause is required to
-- parse it into a document; PostgreSQL parses string literals into jsonb natively and rejects the
-- `FORMAT JSON` value-expression syntax, so there the placeholder resolves to empty.
--   H2  : spring.flyway.placeholders.jsonFormat = "FORMAT JSON"  (application.yml default)
--   PG  : spring.flyway.placeholders.jsonFormat = ""            (overridden by the 01-05 PG IT)
INSERT INTO mock_endpoint (id, method, path, priority, enabled, config, version, created_at, updated_at, updated_by)
VALUES ('00000000-0000-0000-0000-000000000001', 'GET', '/hello', 5, TRUE, '{"description":"walking skeleton seed endpoint"}' ${jsonFormat}, 0,
        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'flyway-seed');

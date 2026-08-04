-- V5: optional truncated request snapshot columns (SNAP-01, D-05).
-- Additive only — no table recreate. Capture remains default-off (SNAP-04 / D-01).
-- Partial indexes omitted: H2 MODE=PostgreSQL may reject CREATE INDEX ... WHERE.

ALTER TABLE request_log ADD COLUMN request_query_json JSONB;
ALTER TABLE request_log ADD COLUMN request_headers_json JSONB;
ALTER TABLE request_log ADD COLUMN request_body_text CLOB;
ALTER TABLE request_log ADD COLUMN request_snapshot_present BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE request_log ADD COLUMN request_snapshot_truncated BOOLEAN NOT NULL DEFAULT FALSE;

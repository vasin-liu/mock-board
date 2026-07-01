-- V3: async call log storage (LOG-03, D-15).
CREATE TABLE request_log (
    id                       UUID          NOT NULL PRIMARY KEY,
    timestamp                TIMESTAMP     NOT NULL,
    method                   VARCHAR(16)   NOT NULL,
    normalized_path          VARCHAR(1024) NOT NULL,
    status_code              INTEGER       NOT NULL,
    outcome                  VARCHAR(32)   NOT NULL,
    duration_ms              BIGINT        NOT NULL,
    client_ip                VARCHAR(64),
    endpoint_id              UUID,
    branch_id                VARCHAR(64),
    endpoint_version         BIGINT,
    request_body_size_bytes  INTEGER,
    request_body_truncated   BOOLEAN       NOT NULL DEFAULT FALSE,
    response_content_type    VARCHAR(128),
    response_body_size_bytes INTEGER       NOT NULL DEFAULT 0,
    delay_ms                 INTEGER,
    delay_saturated          BOOLEAN       NOT NULL DEFAULT FALSE,
    template_render_failed   BOOLEAN       NOT NULL DEFAULT FALSE,
    attribution_summary      VARCHAR(256),
    attribution              JSONB
);

CREATE INDEX idx_request_log_timestamp ON request_log (timestamp DESC);
CREATE INDEX idx_request_log_endpoint_timestamp ON request_log (endpoint_id, timestamp DESC);
CREATE INDEX idx_request_log_status_code ON request_log (status_code);
CREATE INDEX idx_request_log_outcome ON request_log (outcome);

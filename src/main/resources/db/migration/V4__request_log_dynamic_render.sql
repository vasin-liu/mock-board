-- V4: generalize template-only failure flag to dynamic render failure (D-17).
ALTER TABLE request_log RENAME COLUMN template_render_failed TO dynamic_render_failed;

ALTER TABLE request_log ADD COLUMN render_failure_kind VARCHAR(16);
ALTER TABLE request_log ADD COLUMN render_failure_message VARCHAR(1024);

UPDATE request_log
   SET render_failure_kind = 'template'
 WHERE dynamic_render_failed = TRUE;

-- Partial index omitted: H2 MODE=PostgreSQL may reject CREATE INDEX ... WHERE on some versions.
-- PostgreSQL can add idx_request_log_dynamic_render_failed manually if needed for admin filters.

package com.mockboard.engine.routing;

/**
 * In-memory match result for the mock dispatch plane (Phase 2).
 *
 * <p>HTTP status is fixed at 200 in Phase 2 (D-01). This record is never serialized — the filter
 * writes {@code body} and {@code contentType} directly to the servlet response.
 */
public record Route(String body, String contentType) {
}

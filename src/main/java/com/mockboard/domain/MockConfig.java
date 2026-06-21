package com.mockboard.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Structured payload persisted into the {@code jsonb} document column of {@link MockEndpoint}
 * (D-01/D-02). Mapped via Hibernate {@code @JdbcTypeCode(SqlTypes.JSON)} to a record — never a
 * raw String — to avoid H2's double-escaping of JSON string literals (Pitfall 4).
 *
 * <p>Phase 1 carries only a minimal {@code description}. Later phases append matching rules,
 * response branches, templates, and fault config here without a schema migration.
 *
 * <p>{@code @JsonIgnoreProperties(ignoreUnknown = true)} keeps deserialization forward-compatible
 * as the document shape evolves (D-02).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MockConfig(String description) {
}

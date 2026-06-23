package com.mockboard.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Structured payload persisted into the {@code jsonb} document column of {@link MockEndpoint}
 * (D-01/D-02). Mapped via Hibernate {@code @JdbcTypeCode(SqlTypes.JSON)} to a record — never a
 * raw String — to avoid H2's double-escaping of JSON string literals (Pitfall 4).
 *
 * <p>Phase 2 adds {@code body} and {@code contentType} for static responses (RESP-04). Later
 * phases append matching rules, response branches, templates, and fault config here without a
 * schema migration.
 *
 * <p>{@code @JsonIgnoreProperties(ignoreUnknown = true)} keeps deserialization forward-compatible
 * as the document shape evolves (D-02).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MockConfig(
        String description,
        @Size(max = 1_048_576)
        String body,
        @Pattern(regexp = "^[\\w.+-]+/[\\w.+-]+$")
        String contentType) {

  public MockConfig(String description) {
    this(description, null, null);
  }
}

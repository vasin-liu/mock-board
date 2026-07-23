package com.mockboard.admin.dto.imex;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

/**
 * Native mock-board config package wire document (IMEX-04 / D-04). Integer {@code schemaVersion}
 * starts at {@link #CURRENT_SCHEMA_VERSION}. Unknown top-level keys are rejected; nested
 * {@link com.mockboard.domain.MockConfig} keeps {@code ignoreUnknown=true} for evolution (Pitfall 5).
 */
@JsonIgnoreProperties(ignoreUnknown = false)
public record ConfigPackageDocument(
        int schemaVersion,
        Instant exportedAt,
        @NotNull @Valid List<PackageEndpoint> endpoints,
        PackageSettings settings) {

    /** Locked initial package schema (D-04). */
    public static final int CURRENT_SCHEMA_VERSION = 1;
}

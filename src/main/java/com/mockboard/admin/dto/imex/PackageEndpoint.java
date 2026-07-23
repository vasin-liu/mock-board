package com.mockboard.admin.dto.imex;

import com.mockboard.domain.MockConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * One endpoint row inside a native config package. Reuses domain {@link MockConfig} — no parallel
 * wire model (D-01). {@code id} may be null when anonymize strips UUIDs.
 */
public record PackageEndpoint(
        UUID id,
        @NotBlank
        @Pattern(regexp = "^(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS|ANY)$")
        String method,
        @NotBlank
        @Size(max = 512)
        String path,
        Integer priority,
        Boolean enabled,
        @Valid MockConfig config) {
}

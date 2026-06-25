package com.mockboard.admin.dto;

import com.mockboard.domain.MockConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Admin whole-document replace request (D-30). Client must send the current {@code version} for
 * optimistic concurrency; stale values yield 409 {@code VERSION_CONFLICT} (D-32).
 */
public record UpdateMockEndpointRequest(
        @NotBlank
        @Pattern(regexp = "^(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS|ANY)$")
        String method,
        @NotBlank
        @Size(max = 512)
        String path,
        @Valid
        MockConfig config,
        Integer priority,
        Boolean enabled,
        @NotNull Long version) {
}

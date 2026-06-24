package com.mockboard.admin.dto;

import com.mockboard.domain.MockConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Admin create request (ASVS V5). {@code method}/{@code path} are required; {@code config},
 * {@code priority} and {@code enabled} are optional and defaulted server-side. Jakarta Bean
 * Validation runs at the controller boundary so malformed input is rejected with 400 and never
 * reaches the persistence layer (T-1-05).
 */
public record CreateMockEndpointRequest(
        @NotBlank
        @Pattern(regexp = "^(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS|ANY)$")
        String method,
        @NotBlank
        @Size(max = 512)
        String path,
        @Valid
        MockConfig config,
        Integer priority,
        Boolean enabled) {
}

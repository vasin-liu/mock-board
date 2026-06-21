package com.mockboard.admin.dto;

import com.mockboard.domain.MockConfig;
import jakarta.validation.constraints.NotBlank;

/**
 * Admin create request (ASVS V5). {@code method}/{@code path} are required; {@code config},
 * {@code priority} and {@code enabled} are optional and defaulted server-side. Jakarta Bean
 * Validation runs at the controller boundary so malformed input is rejected with 400 and never
 * reaches the persistence layer (T-1-05).
 */
public record CreateMockEndpointRequest(
        @NotBlank String method,
        @NotBlank String path,
        MockConfig config,
        Integer priority,
        Boolean enabled) {
}

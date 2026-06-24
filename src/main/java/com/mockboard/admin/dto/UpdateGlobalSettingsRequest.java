package com.mockboard.admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Admin update request for singleton global fallback settings (D-27/D-28).
 */
public record UpdateGlobalSettingsRequest(
        @Min(100) @Max(599) Integer fallbackStatus,
        @Size(max = 1_048_576) String fallbackBody,
        @Pattern(regexp = "^[\\w.+-]+/[\\w.+-]+$") String fallbackContentType) {
}

package com.mockboard.admin.dto.imex;

/**
 * Global fallback settings subset embedded in a config package (D-01). Field names align with
 * {@link com.mockboard.admin.dto.GlobalSettingsResponse}; {@code updatedAt} is omitted from the
 * portable document.
 */
public record PackageSettings(
        Integer fallbackStatus, String fallbackBody, String fallbackContentType) {
}

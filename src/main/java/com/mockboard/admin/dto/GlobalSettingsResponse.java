package com.mockboard.admin.dto;

import com.mockboard.domain.GlobalSettings;

import java.time.Instant;

/**
 * Admin read model for singleton global fallback settings.
 */
public record GlobalSettingsResponse(
        Integer fallbackStatus, String fallbackBody, String fallbackContentType, Instant updatedAt) {

    public static GlobalSettingsResponse from(GlobalSettings settings) {
        if (settings == null || settings.getUpdatedAt() == null) {
            return empty();
        }
        return new GlobalSettingsResponse(
                settings.getFallbackStatus(),
                settings.getFallbackBody(),
                settings.getFallbackContentType(),
                settings.getUpdatedAt());
    }

    public static GlobalSettingsResponse empty() {
        return new GlobalSettingsResponse(null, null, null, null);
    }
}

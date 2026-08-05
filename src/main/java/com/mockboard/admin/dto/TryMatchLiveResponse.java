package com.mockboard.admin.dto;

import java.util.List;
import java.util.UUID;

/**
 * Confirmed live-send response echo (D-01, D-09).
 *
 * <p>{@code requestLogId} is soft/optional (may be null in v2.3 — async writer race; P2 deep-link).
 * {@code warnings} compacted null → empty list.
 */
public record TryMatchLiveResponse(
        int status,
        String contentType,
        String bodyPreview,
        long durationMs,
        UUID requestLogId,
        List<String> warnings) {

    public TryMatchLiveResponse {
        warnings = warnings != null ? List.copyOf(warnings) : List.of();
    }
}

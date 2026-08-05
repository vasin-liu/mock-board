package com.mockboard.admin.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Confirmed live-send request for {@code POST /api/endpoints/try-match/live} (D-01, D-02, D-04).
 *
 * <p>Separate from evaluate {@link TryMatchRequest} — intentionally omits unsaved-panel and
 * evaluate-only dimensions that invite misuse. Unknown JSON keys are rejected
 * ({@code ignoreUnknown=false}). Server still requires {@code confirm=true} via
 * {@code Boolean.TRUE.equals} (D-02).
 */
@JsonIgnoreProperties(ignoreUnknown = false)
public record TryMatchLiveRequest(
        @NotNull Boolean confirm,
        @Valid @NotNull TryMatchRequest.Sample sample,
        Integer timeoutMs) {}

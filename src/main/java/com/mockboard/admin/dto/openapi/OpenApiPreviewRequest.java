package com.mockboard.admin.dto.openapi;

import jakarta.validation.constraints.NotBlank;

/**
 * POST /api/openapi/preview body — raw OpenAPI document pass-through (D-02).
 * No server session id; the same {@code content} is re-sent on import.
 */
public record OpenApiPreviewRequest(
        @NotBlank String content, String filename) {
}

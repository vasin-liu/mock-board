package com.mockboard.admin.dto.openapi;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * POST /api/openapi/import body — pass-through content + selections (D-02, D-04).
 * No server session; content is re-parsed on import.
 */
public record OpenApiImportRequest(
        @NotBlank String content,
        @NotNull List<@Valid OpenApiSelection> selections) {
}

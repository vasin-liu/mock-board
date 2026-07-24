package com.mockboard.admin.dto.openapi;

import java.util.List;

/**
 * Preview result — operations + unsupported-feature warnings; no writes.
 */
public record OpenApiPreviewResponse(
        List<OpenApiOperationPreview> operations, List<OpenApiWarningItem> warnings) {
}

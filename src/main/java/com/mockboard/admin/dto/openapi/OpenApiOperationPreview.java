package com.mockboard.admin.dto.openapi;

import java.util.List;

/**
 * One HTTP operation row in the preview table.
 *
 * <p>Selection {@code key} contract: {@code METHOD + " " + normalizedPath}
 * (e.g. {@code GET /pets}). Stable across preview and import.
 */
public record OpenApiOperationPreview(
        String key,
        String method,
        String path,
        String operationId,
        List<String> tags,
        List<String> statusCodes,
        boolean exists,
        OpenApiConflictAction defaultAction) {
}

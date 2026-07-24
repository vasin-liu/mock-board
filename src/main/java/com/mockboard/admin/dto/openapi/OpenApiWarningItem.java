package com.mockboard.admin.dto.openapi;

/**
 * One skipped / unsupported construct surfaced in the preview Alert (D-17 / OAS-05).
 */
public record OpenApiWarningItem(String kind, String location, String message) {
}

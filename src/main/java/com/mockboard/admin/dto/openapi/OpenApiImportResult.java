package com.mockboard.admin.dto.openapi;

/**
 * Import commit summary counts for the in-page success Alert (D-04).
 * OpenAPI has no settings import or CREATE-from-conflict.
 */
public record OpenApiImportResult(int created, int overwritten, int skipped) {
}

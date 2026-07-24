package com.mockboard.admin.dto.openapi;

/**
 * Per-conflict resolution for OpenAPI import (D-13, D-14). Only {@link #SKIP} and
 * {@link #OVERWRITE} — no CREATE. Missing action on a conflict row defaults to SKIP.
 */
public enum OpenApiConflictAction {
    SKIP,
    OVERWRITE
}

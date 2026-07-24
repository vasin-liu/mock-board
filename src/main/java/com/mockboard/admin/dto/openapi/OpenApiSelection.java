package com.mockboard.admin.dto.openapi;

/**
 * One operation selection for import.
 *
 * <p>{@code key} matches {@link OpenApiOperationPreview#key()}:
 * {@code METHOD + " " + normalizedPath}. Unselected ops are ignored.
 * For conflict rows, null {@code action} defaults to {@link OpenApiConflictAction#SKIP}
 * (D-13).
 */
public record OpenApiSelection(String key, boolean selected, OpenApiConflictAction action) {
}

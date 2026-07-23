package com.mockboard.admin.dto.imex;

/**
 * Per-conflict resolution action (D-05, D-07). Default for unresolved rows is {@link #OVERWRITE}.
 */
public enum ConflictAction {
    OVERWRITE,
    SKIP,
    CREATE
}

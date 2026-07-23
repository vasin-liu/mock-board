package com.mockboard.admin.dto.imex;

/**
 * Import commit summary counts for the in-page success Alert (D-16).
 */
public record ImportResult(
        int created,
        int overwritten,
        int skipped,
        int createdFromConflict,
        boolean settingsImported) {
}

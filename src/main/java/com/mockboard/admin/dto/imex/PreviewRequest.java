package com.mockboard.admin.dto.imex;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * POST /api/import-export/preview body — validate package + detect conflicts (no writes).
 */
public record PreviewRequest(
        @NotNull @Valid ConfigPackageDocument document, @NotNull ImportStrategy strategy) {
}

package com.mockboard.admin.dto.imex;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * POST /api/import-export/import body — apply resolutions inside one transaction (D-10).
 */
public record ImportRequest(
        @NotNull @Valid ConfigPackageDocument document,
        @NotNull ImportStrategy strategy,
        boolean importSettings,
        List<@Valid Resolution> resolutions) {
}

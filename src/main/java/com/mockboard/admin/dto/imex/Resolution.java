package com.mockboard.admin.dto.imex;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * User override for a single preview conflict ({@code conflictKey} + action).
 */
public record Resolution(
        @NotBlank String conflictKey, @NotNull ConflictAction action) {
}

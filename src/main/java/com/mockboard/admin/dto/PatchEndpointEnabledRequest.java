package com.mockboard.admin.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Admin PATCH body for list-level enabled toggle only (D-31). Does not require {@code responses[]}.
 */
public record PatchEndpointEnabledRequest(@NotNull Boolean enabled) {}

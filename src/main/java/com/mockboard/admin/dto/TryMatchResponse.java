package com.mockboard.admin.dto;

import com.mockboard.logging.AttributionPayload;

import java.util.List;
import java.util.UUID;

/**
 * Admin try-match / dry-run response (D-01, D-06, D-07, D-08).
 *
 * <p>{@code nearMisses} is additive (D-08); compact null → empty list for ctor safety.
 */
public record TryMatchResponse(
        boolean matched,
        String scopeUsed,
        UUID endpointId,
        String branchId,
        Integer branchListIndex,
        String branchName,
        Boolean defaultBranch,
        Integer statusCode,
        AttributionPayload attribution,
        List<String> warnings,
        List<NearMissCandidate> nearMisses) {

    public TryMatchResponse {
        warnings = warnings != null ? List.copyOf(warnings) : List.of();
        nearMisses = nearMisses != null ? List.copyOf(nearMisses) : List.of();
    }
}

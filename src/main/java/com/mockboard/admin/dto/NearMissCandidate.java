package com.mockboard.admin.dto;

import java.util.List;
import java.util.UUID;

/**
 * Panel near-miss candidate for try-match evaluate responses (D-08).
 *
 * <p>{@code distance} is diagnostic sort order only — never an engine match score (D-05, NEAR-04).
 */
public record NearMissCandidate(
        UUID endpointId,
        String branchId,
        String branchName,
        int branchListIndex,
        double distance,
        List<String> failedQuery,
        List<String> failedHeader,
        List<FailedAssertDetail> failedBody) {

    public NearMissCandidate {
        failedQuery = failedQuery != null ? List.copyOf(failedQuery) : List.of();
        failedHeader = failedHeader != null ? List.copyOf(failedHeader) : List.of();
        failedBody = failedBody != null ? List.copyOf(failedBody) : List.of();
    }
}

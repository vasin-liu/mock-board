package com.mockboard.engine.matching;

import java.util.List;
import java.util.UUID;

/**
 * Endpoint shell with compiled path matcher and branch list (Stage 1 winner).
 */
public record IndexedEndpoint(
        UUID endpointId,
        long endpointVersion,
        String method,
        String path,
        PathType pathType,
        Object compiledPathMatcher,
        int pathSpecificityScore,
        int priority,
        String sortId,
        List<IndexedBranch> branches) {

    public IndexedEndpoint {
        branches = List.copyOf(branches);
    }
}

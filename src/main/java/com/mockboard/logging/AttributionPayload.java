package com.mockboard.logging;

import java.util.List;

/**
 * Full match attribution payload stored in JSONB (LOG-02, D-07–D-11).
 */
public record AttributionPayload(
        String explanation,
        String scoringNarrative,
        String pathMatchType,
        List<String> matchedQueryRules,
        List<String> matchedHeaderRules,
        String matchedBodyRule,
        boolean defaultBranch,
        Long endpointVersion) {

    public AttributionPayload {
        matchedQueryRules = matchedQueryRules != null ? List.copyOf(matchedQueryRules) : List.of();
        matchedHeaderRules = matchedHeaderRules != null ? List.copyOf(matchedHeaderRules) : List.of();
    }
}

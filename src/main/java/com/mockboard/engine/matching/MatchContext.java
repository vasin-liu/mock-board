package com.mockboard.engine.matching;

import java.util.Map;

/**
 * Rich match snapshot for attribution without bloating {@link MatchResult}.
 */
public record MatchContext(IndexedEndpoint endpoint, IndexedBranch branch, Map<String, String> urlParams) {

    public MatchContext {
        urlParams = urlParams != null ? Map.copyOf(urlParams) : Map.of();
    }
}

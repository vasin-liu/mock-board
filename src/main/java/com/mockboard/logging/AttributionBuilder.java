package com.mockboard.logging;

import com.mockboard.engine.matching.MatchContext;
import com.mockboard.engine.matching.MatchRequest;

/**
 * Server-side match attribution assembly (LOG-02). RED stub — replaced in Task 2.
 */
public final class AttributionBuilder {

    private AttributionBuilder() {}

    public static AttributionPayload build(MatchContext context, MatchRequest request) {
        return null;
    }

    public static AttributionPayload buildStatic(LogOutcome outcome, String method, String normalizedPath) {
        return null;
    }

    public static String summarize(AttributionPayload payload) {
        return null;
    }

    public static boolean isCatchall(com.mockboard.engine.matching.IndexedEndpoint endpoint) {
        return false;
    }
}

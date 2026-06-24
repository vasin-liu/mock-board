package com.mockboard.engine.matching;

import com.mockboard.engine.routing.Route;

import java.util.UUID;

/**
 * Winning route selected by the scoring engine.
 */
public record MatchResult(UUID endpointId, String body, String contentType) {

    public static MatchResult from(IndexedRoute route) {
        return new MatchResult(route.endpointId(), route.responseBody(), route.responseContentType());
    }

    public Route toRoute() {
        return new Route(body, contentType);
    }
}

package com.mockboard.engine.matching;

import com.mockboard.domain.MockConfig;
import com.mockboard.engine.routing.Route;

import java.util.List;
import java.util.UUID;

/**
 * Winning route selected by the two-stage scoring engine.
 */
public record MatchResult(
        UUID endpointId,
        String branchId,
        int statusCode,
        String body,
        String contentType,
        List<MockConfig.ResponseHeader> headers) {

    public MatchResult {
        headers = headers != null ? List.copyOf(headers) : List.of();
    }

    public static MatchResult from(IndexedEndpoint endpoint, IndexedBranch branch) {
        return new MatchResult(
                endpoint.endpointId(),
                branch.branchId(),
                branch.statusCode(),
                branch.body(),
                branch.contentType(),
                branch.headers() != null ? branch.headers() : List.of());
    }

    public Route toRoute() {
        return new Route(body, contentType);
    }
}

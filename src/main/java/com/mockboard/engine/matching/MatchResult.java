package com.mockboard.engine.matching;

import com.mockboard.domain.MockConfig;
import com.mockboard.engine.routing.Route;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Winning route selected by the two-stage scoring engine.
 */
public record MatchResult(
        UUID endpointId,
        long endpointVersion,
        String branchId,
        MockConfig.BodyMode bodyMode,
        Map<String, String> urlParams,
        int statusCode,
        String body,
        String contentType,
        List<MockConfig.ResponseHeader> headers,
        Integer delayMs,
        MockConfig.FaultMode faultMode,
        MockConfig.TimeoutStyle timeoutStyle,
        MockConfig.MalformedPreset malformedPreset) {

    public MatchResult {
        headers = headers != null ? List.copyOf(headers) : List.of();
        urlParams = urlParams != null ? Map.copyOf(urlParams) : Map.of();
    }

    public static MatchResult from(IndexedEndpoint endpoint, IndexedBranch branch, Map<String, String> urlParams) {
        return new MatchResult(
                endpoint.endpointId(),
                endpoint.endpointVersion(),
                branch.branchId(),
                branch.bodyMode(),
                urlParams,
                branch.statusCode(),
                branch.body(),
                branch.contentType(),
                branch.headers() != null ? branch.headers() : List.of(),
                branch.delayMs(),
                branch.faultMode(),
                branch.timeoutStyle(),
                branch.malformedPreset());
    }

    public static MatchResult from(IndexedEndpoint endpoint, IndexedBranch branch) {
        return from(endpoint, branch, Map.of());
    }

    public Route toRoute() {
        return new Route(body, contentType);
    }
}

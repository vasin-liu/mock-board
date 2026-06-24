package com.mockboard.engine.matching;

import com.mockboard.dispatch.RequestBodyReader.BodySnapshot;

import java.util.List;
import java.util.Map;

/**
 * Normalized inbound request context for multidimensional matching.
 */
public record MatchRequest(
        String method,
        String normalizedPath,
        Map<String, List<String>> queryParams,
        Map<String, String> headers,
        BodySnapshot bodySnapshot) {

    public static MatchRequest ofPathOnly(String method, String normalizedPath) {
        return new MatchRequest(method, normalizedPath, Map.of(), Map.of(), null);
    }
}

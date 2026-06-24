package com.mockboard.engine.routing;

import com.mockboard.dispatch.RequestBodyReader.BodySnapshot;
import com.mockboard.engine.matching.BodyMatcher;
import com.mockboard.engine.matching.FallbackConfig;
import com.mockboard.engine.matching.HeaderMatcher;
import com.mockboard.engine.matching.IndexedRoute;
import com.mockboard.engine.matching.MatchRequest;
import com.mockboard.engine.matching.MatchResult;
import com.mockboard.engine.matching.MatchScorer;
import com.mockboard.engine.matching.PathMatcher;
import com.mockboard.engine.matching.QueryMatcher;
import tools.jackson.databind.ObjectMapper;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Immutable scored routing snapshot for multidimensional matching (D-08/D-34).
 */
public final class RoutingTable {

    private final List<IndexedRoute> routes;
    private final FallbackConfig fallback;
    private final ObjectMapper objectMapper;

    public RoutingTable(List<IndexedRoute> routes, FallbackConfig fallback, ObjectMapper objectMapper) {
        this.routes = List.copyOf(routes);
        this.fallback = fallback != null ? fallback : new FallbackConfig(null, null, null);
        this.objectMapper = objectMapper;
    }

    public FallbackConfig fallback() {
        return fallback;
    }

    public Optional<MatchResult> match(MatchRequest request) {
        Comparator<IndexedRoute> order = MatchScorer.winnerOrder(request.method());
        return routes.stream()
                .filter(route -> MatchScorer.methodScore(route.method(), request.method()) != Integer.MAX_VALUE)
                .filter(route -> PathMatcher.matches(
                        route.pathType(),
                        route.compiledPathMatcher(),
                        route.path(),
                        request.normalizedPath()))
                .filter(route -> QueryMatcher.matches(route.queryRules(), request.queryParams()))
                .filter(route -> HeaderMatcher.matches(route.headerRules(), request.headers()))
                .filter(route -> matchesBody(route, request.bodySnapshot()))
                .min(order)
                .map(MatchResult::from);
    }

    /** Backward-compatible exact-path bridge until dispatch filter migrates fully. */
    public Route match(String method, String normalizedPath) {
        return match(MatchRequest.ofPathOnly(method, normalizedPath)).map(MatchResult::toRoute).orElse(null);
    }

    private boolean matchesBody(IndexedRoute route, BodySnapshot bodySnapshot) {
        if (route.bodyRule() == null) {
            return true;
        }
        return BodyMatcher.matches(route.bodyRule(), bodySnapshot, objectMapper, route.bodyRegexPattern());
    }
}

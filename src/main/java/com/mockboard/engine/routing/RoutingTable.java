package com.mockboard.engine.routing;

import com.mockboard.engine.matching.BranchSelector;
import com.mockboard.engine.matching.FallbackConfig;
import com.mockboard.engine.matching.IndexedEndpoint;
import com.mockboard.engine.matching.MatchContext;
import com.mockboard.engine.matching.MatchRequest;
import com.mockboard.engine.matching.MatchResult;
import com.mockboard.engine.matching.MatchScorer;
import com.mockboard.engine.matching.PathMatcher;
import tools.jackson.databind.ObjectMapper;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Immutable scored routing snapshot for two-stage matching (D-08/D-12/D-34).
 */
public final class RoutingTable {

    private final List<IndexedEndpoint> endpoints;
    private final FallbackConfig fallback;
    private final ObjectMapper objectMapper;

    public RoutingTable(List<IndexedEndpoint> endpoints, FallbackConfig fallback, ObjectMapper objectMapper) {
        this.endpoints = List.copyOf(endpoints);
        this.fallback = fallback != null ? fallback : new FallbackConfig(null, null, null);
        this.objectMapper = objectMapper;
    }

    public FallbackConfig fallback() {
        return fallback;
    }

    /** Immutable snapshot of indexed endpoints (for scoped try-match filtering). */
    public List<IndexedEndpoint> endpoints() {
        return endpoints;
    }

    public Optional<MatchResult> match(MatchRequest request) {
        return matchContext(request).map(ctx -> MatchResult.from(ctx.endpoint(), ctx.branch(), ctx.urlParams()));
    }

    public Optional<MatchContext> matchContext(MatchRequest request) {
        Comparator<IndexedEndpoint> order = MatchScorer.winnerOrder(request.method());
        return endpoints.stream()
                .filter(ep -> MatchScorer.methodScore(ep.method(), request.method()) != Integer.MAX_VALUE)
                .filter(ep -> PathMatcher.matches(
                        ep.pathType(),
                        ep.compiledPathMatcher(),
                        ep.path(),
                        request.normalizedPath()))
                .min(order)
                .flatMap(ep -> {
                    Map<String, String> urlParams =
                            PathMatcher.extractUrlParams(
                                    ep.pathType(),
                                    ep.compiledPathMatcher(),
                                    request.normalizedPath());
                    return BranchSelector.select(ep, request, objectMapper)
                            .map(branch -> new MatchContext(ep, branch, urlParams));
                });
    }

    /** Backward-compatible exact-path bridge until dispatch filter migrates fully. */
    public Route match(String method, String normalizedPath) {
        return match(MatchRequest.ofPathOnly(method, normalizedPath)).map(MatchResult::toRoute).orElse(null);
    }
}

package com.mockboard.engine.matching;

import java.util.Comparator;

/**
 * Deterministic winner ordering for multidimensional matching (D-04/D-12/D-15).
 */
public final class MatchScorer {

    private MatchScorer() {
    }

    public static int methodScore(String routeMethod, String requestMethod) {
        if ("ANY".equalsIgnoreCase(routeMethod)) {
            return 1;
        }
        return routeMethod.equalsIgnoreCase(requestMethod) ? 0 : Integer.MAX_VALUE;
    }

    public static Comparator<IndexedRoute> winnerOrder(String requestMethod) {
        return Comparator.comparingInt((IndexedRoute route) -> methodScore(route.method(), requestMethod))
                .thenComparingInt(IndexedRoute::pathSpecificityScore)
                .thenComparingInt(IndexedRoute::priority)
                .thenComparing(IndexedRoute::sortId);
    }
}

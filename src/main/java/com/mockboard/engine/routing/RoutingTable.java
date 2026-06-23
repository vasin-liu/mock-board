package com.mockboard.engine.routing;

import java.util.Map;

/**
 * Immutable routing snapshot for exact method + normalized-path matching (D-08, D-10).
 *
 * <p>Backed by an unmodifiable map keyed {@code method + " " + normalizedPath}. Never mutated
 * in place — {@link RouteRegistry} publishes a brand-new table on each rebuild.
 */
public final class RoutingTable {

    private final Map<String, Route> routes;

    public RoutingTable(Map<String, Route> routes) {
        this.routes = Map.copyOf(routes);
    }

    public Route match(String method, String normalizedPath) {
        return routes.get(method + " " + normalizedPath);
    }
}

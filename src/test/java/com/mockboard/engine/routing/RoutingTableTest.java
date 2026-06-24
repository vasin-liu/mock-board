package com.mockboard.engine.routing;

import com.mockboard.engine.matching.FallbackConfig;
import com.mockboard.engine.matching.IndexedRoute;
import com.mockboard.engine.matching.MatchRequest;
import com.mockboard.engine.matching.PathPatternClassifier;
import com.mockboard.engine.matching.PathType;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RoutingTableTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void selectsMostSpecificOverlappingRoute() {
        String exactPath = "/orders";
        String paramPath = "/orders/{id}";
        IndexedRoute exact = indexed("GET", exactPath, PathType.EXACT, null, 0, 5);
        IndexedRoute param = indexed("GET", paramPath, PathType.PARAM, PathPatternClassifier.compile(paramPath, PathType.PARAM), 20, 1);
        RoutingTable table = table(List.of(param, exact), null);

        assertThat(table.match("GET", "/orders").body()).isEqualTo("exact");
        assertThat(table.match(MatchRequest.ofPathOnly("GET", "/orders/42"))).isPresent();
    }

    @Test
    void returnsEmptyWhenNoMatch() {
        RoutingTable table = table(List.of(indexed("GET", "/x", PathType.EXACT, null, 0, 5)), null);
        assertThat(table.match(MatchRequest.ofPathOnly("GET", "/missing"))).isEmpty();
    }

    @Test
    void exposesFallbackConfig() {
        FallbackConfig fallback = new FallbackConfig(418, "teapot", "text/plain");
        RoutingTable table = table(List.of(), fallback);
        assertThat(table.fallback()).isEqualTo(fallback);
    }

    @Test
    void isImmutable() {
        List<IndexedRoute> backing = new ArrayList<>();
        backing.add(indexed("GET", "/x", PathType.EXACT, null, 0, 5));
        RoutingTable table = table(backing, null);
        backing.add(indexed("GET", "/y", PathType.EXACT, null, 0, 5));
        assertThat(table.match("GET", "/y")).isNull();
    }

    private RoutingTable table(List<IndexedRoute> routes, FallbackConfig fallback) {
        return new RoutingTable(routes, fallback, objectMapper);
    }

    private IndexedRoute indexed(
            String method, String path, PathType type, Object compiled, int pathScore, int priority) {
        return new IndexedRoute(
                UUID.randomUUID(),
                method,
                path,
                type,
                compiled,
                pathScore,
                priority,
                UUID.randomUUID().toString(),
                List.of(),
                List.of(),
                null,
                null,
                "exact",
                "application/json");
    }
}

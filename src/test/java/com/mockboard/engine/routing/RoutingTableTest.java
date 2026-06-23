package com.mockboard.engine.routing;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RoutingTableTest {

    @Test
    void matchesExactMethodAndPath() {
        Route route = new Route("{\"ok\":true}", "application/json");
        RoutingTable table = new RoutingTable(Map.of("GET /orders", route));

        assertThat(table.match("GET", "/orders")).isEqualTo(route);
        assertThat(table.match("POST", "/orders")).isNull();
        assertThat(table.match("GET", "/missing")).isNull();
    }

    @Test
    void isImmutable() {
        Map<String, Route> backing = new HashMap<>();
        Route route = new Route("x", "text/plain");
        backing.put("GET /x", route);
        RoutingTable table = new RoutingTable(backing);

        backing.put("GET /y", new Route("y", "text/plain"));

        assertThat(table.match("GET", "/x")).isEqualTo(route);
        assertThat(table.match("GET", "/y")).isNull();
    }
}

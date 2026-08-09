package com.mockboard.engine.routing;

import com.mockboard.dispatch.RequestBodyReader;
import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.FallbackConfig;
import com.mockboard.engine.matching.HeaderMatcher;
import com.mockboard.engine.matching.HeaderMatchType;
import com.mockboard.engine.matching.IndexedBranch;
import com.mockboard.engine.matching.IndexedEndpoint;
import com.mockboard.engine.matching.JsonSemanticMode;
import com.mockboard.engine.matching.MatchRequest;
import com.mockboard.engine.matching.MatchResult;
import com.mockboard.engine.matching.PathPatternClassifier;
import com.mockboard.engine.matching.PathType;
import com.mockboard.engine.matching.QueryMatchType;
import com.mockboard.engine.matching.QueryMatcher;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RoutingTableTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void selectsMostSpecificOverlappingRoute() {
        String exactPath = "/orders";
        String paramPath = "/orders/{id}";
        IndexedEndpoint exact = endpoint(
                "GET",
                exactPath,
                PathType.EXACT,
                null,
                0,
                5,
                defaultBranch("exact-body"));
        IndexedEndpoint param = endpoint(
                "GET",
                paramPath,
                PathType.PARAM,
                PathPatternClassifier.compile(paramPath, PathType.PARAM),
                20,
                1,
                defaultBranch("param-body"));
        RoutingTable table = table(List.of(param, exact), null);

        assertThat(table.match("GET", "/orders").body()).isEqualTo("exact-body");
        assertThat(table.match(MatchRequest.ofPathOnly("GET", "/orders/42"))).isPresent();
    }

    @Test
    void endpointPriorityBeforeBranchSelection() {
        String path = "/api/items";
        IndexedEndpoint lowPriority = endpoint(
                "GET",
                path,
                PathType.EXACT,
                null,
                0,
                10,
                branchWithQuery("low", 0, "tier", "basic", "low-body"),
                defaultBranch("low-default"));
        IndexedEndpoint highPriority = endpoint(
                "GET",
                path,
                PathType.EXACT,
                null,
                0,
                1,
                branchWithQuery("high", 0, "tier", "basic", "high-body"),
                defaultBranch("high-default"));
        RoutingTable table = table(List.of(lowPriority, highPriority), null);

        MatchRequest request = request("GET", "/api/items", Map.of("tier", List.of("basic")), Map.of(), null);
        MatchResult result = table.match(request).orElseThrow();

        assertThat(result.body()).isEqualTo("high-body");
    }

    @Test
    void selectsBranchByQueryCondition() {
        var queryRule = QueryMatcher.CompiledQueryRule.from(
                new MockConfig.QueryRule("a", QueryMatchType.EXACT, "1"));
        IndexedBranch branchA = branch("branch-a", 0, true, false, List.of(queryRule), List.of(), null, "body-a");
        IndexedBranch branchB = branch("branch-b", 1, true, true, List.of(), List.of(), null, "body-b");
        IndexedEndpoint endpoint = endpoint(
                "GET", "/test", PathType.EXACT, null, 0, 5, branchA, branchB);
        RoutingTable table = table(List.of(endpoint), null);

        MatchRequest matchA = request("GET", "/test", Map.of("a", List.of("1")), Map.of(), null);
        MatchRequest matchDefault = request("GET", "/test", Map.of(), Map.of(), null);

        assertThat(table.match(matchA)).map(MatchResult::body).contains("body-a");
        assertThat(table.match(matchDefault)).map(MatchResult::body).contains("body-b");
    }

    @Test
    void overlappingNonDefaultBranchesUseSpecificityTieBreak() {
        var headerRule = HeaderMatcher.CompiledHeaderRule.from(
                new MockConfig.HeaderRule("X-Test", HeaderMatchType.EXACT, "yes"));
        MockConfig.BodyRule bodyRule =
                new MockConfig.BodyRule(BodyMatchType.JSON_EQUAL, "{\"status\":\"ok\"}", JsonSemanticMode.EQUAL, null, null, null);
        IndexedBranch headerBranch =
                branch("header-branch", 0, true, false, List.of(), List.of(headerRule), null, "header-body");
        IndexedBranch bodyBranch =
                branch("body-branch", 1, true, false, List.of(), List.of(), bodyRule, "body-body");
        IndexedBranch defaultBranch = defaultBranch("default-body");
        IndexedEndpoint endpoint = endpoint(
                "POST", "/overlap", PathType.EXACT, null, 0, 5, headerBranch, bodyBranch, defaultBranch);
        RoutingTable table = table(List.of(endpoint), null);

        MatchRequest request = request(
                "POST",
                "/overlap",
                Map.of(),
                Map.of("x-test", "yes"),
                "{\"status\":\"ok\"}");
        MatchResult result = table.match(request).orElseThrow();

        assertThat(result.body()).isEqualTo("body-body");
        assertThat(result.branchId()).isEqualTo("body-branch");
    }

    @Test
    void returnsEmptyWhenNoMatch() {
        RoutingTable table = table(
                List.of(endpoint("GET", "/x", PathType.EXACT, null, 0, 5, defaultBranch("x"))), null);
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
        List<IndexedEndpoint> backing = new ArrayList<>();
        backing.add(endpoint("GET", "/x", PathType.EXACT, null, 0, 5, defaultBranch("x")));
        RoutingTable table = table(backing, null);
        backing.add(endpoint("GET", "/y", PathType.EXACT, null, 0, 5, defaultBranch("y")));
        assertThat(table.match("GET", "/y")).isNull();
    }

    private RoutingTable table(List<IndexedEndpoint> endpoints, FallbackConfig fallback) {
        return new RoutingTable(endpoints, fallback, objectMapper);
    }

    private static IndexedEndpoint endpoint(
            String method,
            String path,
            PathType type,
            Object compiled,
            int pathScore,
            int priority,
            IndexedBranch... branches) {
        return new IndexedEndpoint(
                UUID.randomUUID(),
                1L,
                method,
                path,
                type,
                compiled,
                pathScore,
                priority,
                UUID.randomUUID().toString(),
                List.of(branches));
    }

    private static IndexedBranch defaultBranch(String body) {
        return branch("default", 99, true, true, List.of(), List.of(), null, body);
    }

    private static IndexedBranch branchWithQuery(
            String branchId, int listIndex, String param, String value, String body) {
        var queryRule = QueryMatcher.CompiledQueryRule.from(
                new MockConfig.QueryRule(param, QueryMatchType.EXACT, value));
        return branch(branchId, listIndex, true, false, List.of(queryRule), List.of(), null, body);
    }

    private static IndexedBranch branch(
            String branchId,
            int listIndex,
            boolean enabled,
            boolean isDefault,
            List<QueryMatcher.CompiledQueryRule> queryRules,
            List<HeaderMatcher.CompiledHeaderRule> headerRules,
            MockConfig.BodyRule bodyRule,
            String body) {
        return new IndexedBranch(
                branchId,
                listIndex,
                enabled,
                isDefault,
                queryRules,
                headerRules,
                bodyRule,
                null,
                200,
                "application/json",
                List.of(),
                MockConfig.BodyMode.STATIC,
                body,
                null,
                null,
                null,
                null);
    }

    private static MatchRequest request(
            String method,
            String path,
            Map<String, List<String>> queryParams,
            Map<String, String> headers,
            String body) {
        RequestBodyReader.BodySnapshot snapshot =
                body != null ? new RequestBodyReader.BodySnapshot(body.getBytes(), body, "application/json") : null;
        return new MatchRequest(method, path, queryParams, headers, snapshot);
    }
}

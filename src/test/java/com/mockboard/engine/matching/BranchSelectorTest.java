package com.mockboard.engine.matching;

import com.mockboard.dispatch.RequestBodyReader;
import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class BranchSelectorTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
    }

    @Test
    void nonDefaultMatchBeatsDefault() {
        var queryRule = QueryMatcher.CompiledQueryRule.from(
                new MockConfig.QueryRule("tier", QueryMatchType.EXACT, "vip"));
        IndexedBranch specific = branch("specific", 0, true, false, List.of(queryRule), List.of(), null, "vip-body");
        IndexedBranch defaultBranch = branch("default", 1, true, true, List.of(), List.of(), null, "default-body");

        MatchRequest request = request(Map.of("tier", List.of("vip")), Map.of(), null);
        Optional<IndexedBranch> selected = select(List.of(specific, defaultBranch), request);

        assertThat(selected).contains(specific);
        assertThat(selected.get().body()).isEqualTo("vip-body");
    }

    @Test
    void defaultReturnedWhenNonDefaultMissesEvenIfDefaultHasConditions() {
        var queryRule = QueryMatcher.CompiledQueryRule.from(
                new MockConfig.QueryRule("tier", QueryMatchType.EXACT, "vip"));
        IndexedBranch specific = branch("specific", 0, true, false, List.of(queryRule), List.of(), null, "vip-body");
        IndexedBranch defaultBranch = branch("default", 1, true, true, List.of(queryRule), List.of(), null, "default-body");

        MatchRequest request = request(Map.of("tier", List.of("guest")), Map.of(), null);
        Optional<IndexedBranch> selected = select(List.of(specific, defaultBranch), request);

        assertThat(selected).contains(defaultBranch);
    }

    @Test
    void defaultReturnedWhenAllNonDefaultDisabled() {
        var queryRule = QueryMatcher.CompiledQueryRule.from(
                new MockConfig.QueryRule("tier", QueryMatchType.EXACT, "vip"));
        IndexedBranch disabled = branch("disabled", 0, false, false, List.of(queryRule), List.of(), null, "disabled-body");
        IndexedBranch defaultBranch = branch("default", 1, true, true, List.of(), List.of(), null, "default-body");

        MatchRequest request = request(Map.of("tier", List.of("vip")), Map.of(), null);
        Optional<IndexedBranch> selected = select(List.of(disabled, defaultBranch), request);

        assertThat(selected).contains(defaultBranch);
    }

    @Test
    void emptyConditionNonDefaultMatchesAnyButLosesToMoreSpecificBranch() {
        IndexedBranch catchAll = branch("catch-all", 0, true, false, List.of(), List.of(), null, "catch-all-body");
        var queryRule = QueryMatcher.CompiledQueryRule.from(
                new MockConfig.QueryRule("tier", QueryMatchType.EXACT, "vip"));
        IndexedBranch specific = branch("specific", 1, true, false, List.of(queryRule), List.of(), null, "vip-body");
        IndexedBranch defaultBranch = branch("default", 2, true, true, List.of(), List.of(), null, "default-body");

        MatchRequest request = request(Map.of("tier", List.of("vip")), Map.of(), null);
        Optional<IndexedBranch> selected = select(List.of(catchAll, specific, defaultBranch), request);

        assertThat(selected).contains(specific);
    }

    @Test
    void zeroEnabledBranchesReturnsEmpty() {
        IndexedBranch disabled = branch("disabled", 0, false, false, List.of(), List.of(), null, "body");
        IndexedBranch disabledDefault = branch("default", 1, false, true, List.of(), List.of(), null, "default");

        MatchRequest request = request(Map.of(), Map.of(), null);
        Optional<IndexedBranch> selected = select(List.of(disabled, disabledDefault), request);

        assertThat(selected).isEmpty();
    }

    @Test
    void disabledNonDefaultSkippedEnabledSpecificBeatsEnabledCatchAll() {
        var queryRule = QueryMatcher.CompiledQueryRule.from(
                new MockConfig.QueryRule("tier", QueryMatchType.EXACT, "vip"));
        IndexedBranch disabledSpecific =
                branch("disabled-specific", 0, false, false, List.of(queryRule), List.of(), null, "disabled-vip");
        IndexedBranch catchAll = branch("catch-all", 1, true, false, List.of(), List.of(), null, "catch-all-body");
        IndexedBranch specific = branch("specific", 2, true, false, List.of(queryRule), List.of(), null, "vip-body");

        MatchRequest request = request(Map.of("tier", List.of("vip")), Map.of(), null);
        Optional<IndexedBranch> selected = select(List.of(disabledSpecific, catchAll, specific), request);

        assertThat(selected).contains(specific);
        assertThat(selected.get().enabled()).isTrue();
    }

    private Optional<IndexedBranch> select(List<IndexedBranch> branches, MatchRequest request) {
        IndexedEndpoint endpoint = new IndexedEndpoint(
                UUID.randomUUID(),
                1L,
                "GET",
                "/test",
                PathType.EXACT,
                null,
                0,
                5,
                UUID.randomUUID().toString(),
                branches);
        return BranchSelector.select(endpoint, request, objectMapper);
    }

    private static MatchRequest request(
            Map<String, List<String>> queryParams, Map<String, String> headers, String body) {
        RequestBodyReader.BodySnapshot snapshot =
                body != null ? new RequestBodyReader.BodySnapshot(body.getBytes(), body, "application/json") : null;
        return new MatchRequest("GET", "/test", queryParams, headers, snapshot);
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
}

package com.mockboard.logging;

import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.HeaderMatcher;
import com.mockboard.engine.matching.HeaderMatchType;
import com.mockboard.engine.matching.IndexedBranch;
import com.mockboard.engine.matching.IndexedEndpoint;
import com.mockboard.engine.matching.JsonAssertOp;
import com.mockboard.engine.matching.JsonSemanticMode;
import com.mockboard.engine.matching.MultipartFieldOp;
import com.mockboard.engine.matching.MatchContext;
import com.mockboard.engine.matching.MatchRequest;
import com.mockboard.engine.matching.PathType;
import com.mockboard.engine.matching.QueryMatchType;
import com.mockboard.engine.matching.QueryMatcher;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * LOG-02 — Stage 1/2 attribution narratives and outcome explanations (D-07–D-09, D-14).
 */
class AttributionBuilderTest {

    @Test
    void stage1ScoringNarrativeIncludesMethodPathAndPriority() {
        IndexedEndpoint endpoint = endpoint("GET", "/orders/{id}", PathType.PARAM, 20, 3);
        IndexedBranch branch = defaultBranch("body");
        MatchContext context = new MatchContext(endpoint, branch, Map.of("id", "42"));
        MatchRequest request = MatchRequest.ofPathOnly("GET", "/orders/42");

        AttributionPayload payload = AttributionBuilder.build(context, request);

        assertThat(payload).isNotNull();
        assertThat(payload.scoringNarrative()).contains("方法特异性");
        assertThat(payload.scoringNarrative()).contains("路径特异性(20)");
        assertThat(payload.scoringNarrative()).contains("优先级(3)");
        assertThat(payload.pathMatchType()).isEqualTo("路径参数");
    }

    @Test
    void stage2MatchedRulesSummarized() {
        var queryRule = QueryMatcher.CompiledQueryRule.from(
                new MockConfig.QueryRule("tier", QueryMatchType.EXACT, "pro"));
        var headerRule = HeaderMatcher.CompiledHeaderRule.from(
                new MockConfig.HeaderRule("X-Trace", HeaderMatchType.PRESENT, null));
        MockConfig.BodyRule bodyRule =
                new MockConfig.BodyRule(BodyMatchType.JSON_PATH, "$.active", JsonSemanticMode.EQUAL, null, null, null);
        IndexedBranch branch =
                branch("branch-a", false, List.of(queryRule), List.of(headerRule), bodyRule, "pro-body");
        IndexedEndpoint endpoint = endpoint("POST", "/api/items", PathType.EXACT, 0, 5);
        MatchContext context = new MatchContext(endpoint, branch, Map.of());
        MatchRequest request =
                new MatchRequest("POST", "/api/items", Map.of("tier", List.of("pro")), Map.of(), null);

        AttributionPayload payload = AttributionBuilder.build(context, request);

        assertThat(payload.matchedQueryRules()).anyMatch(r -> r.contains("tier"));
        assertThat(payload.matchedHeaderRules()).anyMatch(r -> r.contains("X-Trace"));
        assertThat(payload.matchedBodyRule()).isEqualTo("body json_path $.active");
        assertThat(payload.defaultBranch()).isFalse();
    }

    @Test
    void jsonAssertBodyRuleSummarizesPathAndOpPairs() {
        MockConfig.BodyRule bodyRule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        null,
                        null,
                        List.of(
                                new MockConfig.BodyAssert("$.items", JsonAssertOp.EMPTY, null),
                                new MockConfig.BodyAssert("$.id", JsonAssertOp.EQ, "\"u1\"")), null, null);
        IndexedBranch branch =
                branch("branch-ja", false, List.of(), List.of(), bodyRule, "ja-body");
        IndexedEndpoint endpoint = endpoint("POST", "/api/ja", PathType.EXACT, 0, 5);
        MatchContext context = new MatchContext(endpoint, branch, Map.of());
        MatchRequest request = MatchRequest.ofPathOnly("POST", "/api/ja");

        AttributionPayload payload = AttributionBuilder.build(context, request);

        assertThat(payload.matchedBodyRule())
                .isEqualTo("body json_assert $.items EMPTY && $.id EQ");
    }

    @Test
    void jsonAssertGroupsSummarizesWithOrJoiners() {
        MockConfig.BodyRule bodyRule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        null,
                        null,
                        null,
                        List.of(
                                List.of(new MockConfig.BodyAssert("$.a", JsonAssertOp.EQ, "\"1\"")),
                                List.of(
                                        new MockConfig.BodyAssert("$.b", JsonAssertOp.EXISTS, null),
                                        new MockConfig.BodyAssert("$.c", JsonAssertOp.NOT_EMPTY, null))), null);
        IndexedBranch branch =
                branch("branch-or", false, List.of(), List.of(), bodyRule, "or-body");
        IndexedEndpoint endpoint = endpoint("POST", "/api/or", PathType.EXACT, 0, 5);
        MatchContext context = new MatchContext(endpoint, branch, Map.of());
        MatchRequest request = MatchRequest.ofPathOnly("POST", "/api/or");

        AttributionPayload payload = AttributionBuilder.build(context, request);

        assertThat(payload.matchedBodyRule())
                .isEqualTo("body json_assert $.a EQ || $.b EXISTS && $.c NOT_EMPTY");
    }

    @Test
    void jsonAssertGroupsWinIgnoresFlatAssertsInSummary() {
        MockConfig.BodyRule bodyRule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        null,
                        null,
                        List.of(new MockConfig.BodyAssert("$.ignored", JsonAssertOp.EMPTY, null)),
                        List.of(List.of(new MockConfig.BodyAssert("$.kept", JsonAssertOp.EQ, "\"x\""))), null);
        IndexedBranch branch =
                branch("branch-win", false, List.of(), List.of(), bodyRule, "win-body");
        IndexedEndpoint endpoint = endpoint("POST", "/api/win", PathType.EXACT, 0, 5);
        MatchContext context = new MatchContext(endpoint, branch, Map.of());
        MatchRequest request = MatchRequest.ofPathOnly("POST", "/api/win");

        AttributionPayload payload = AttributionBuilder.build(context, request);

        assertThat(payload.matchedBodyRule()).isEqualTo("body json_assert $.kept EQ");
        assertThat(payload.matchedBodyRule()).doesNotContain("ignored");
    }

    @Test
    void jsonAssertNullOrEmptyAssertsFallsBackToStableSummary() {
        MockConfig.BodyRule nullAsserts =
                new MockConfig.BodyRule(BodyMatchType.JSON_ASSERT, null, null, null, null, null);
        MockConfig.BodyRule emptyAsserts =
                new MockConfig.BodyRule(BodyMatchType.JSON_ASSERT, null, null, List.of(), null, null);
        IndexedEndpoint endpoint = endpoint("POST", "/api/ja-empty", PathType.EXACT, 0, 5);

        AttributionPayload withNull =
                AttributionBuilder.build(
                        new MatchContext(
                                endpoint,
                                branch("n", false, List.of(), List.of(), nullAsserts, "b"),
                                Map.of()),
                        MatchRequest.ofPathOnly("POST", "/api/ja-empty"));
        AttributionPayload withEmpty =
                AttributionBuilder.build(
                        new MatchContext(
                                endpoint,
                                branch("e", false, List.of(), List.of(), emptyAsserts, "b"),
                                Map.of()),
                        MatchRequest.ofPathOnly("POST", "/api/ja-empty"));

        assertThat(withNull.matchedBodyRule()).isEqualTo("body json_assert");
        assertThat(withEmpty.matchedBodyRule()).isEqualTo("body json_assert");
    }

    @Test
    void multipartFieldsBodyRuleSummarizesNameAndOpPairs() {
        MockConfig.BodyRule bodyRule =
                new MockConfig.BodyRule(
                        BodyMatchType.MULTIPART_FIELDS,
                        null,
                        null,
                        null,
                        null,
                        List.of(
                                new MockConfig.MultipartFieldRule(
                                        "file", MultipartFieldOp.PRESENT, null),
                                new MockConfig.MultipartFieldRule(
                                        "token", MultipartFieldOp.EQUALS, "abc")));
        IndexedBranch branch =
                branch("branch-mp", false, List.of(), List.of(), bodyRule, "mp-body");
        IndexedEndpoint endpoint = endpoint("POST", "/api/mp", PathType.EXACT, 0, 5);
        MatchContext context = new MatchContext(endpoint, branch, Map.of());
        MatchRequest request = MatchRequest.ofPathOnly("POST", "/api/mp");

        AttributionPayload payload = AttributionBuilder.build(context, request);

        assertThat(payload.matchedBodyRule())
                .isEqualTo("body multipart file PRESENT && token EQUALS");
    }

    @Test
    void multipartNullOrEmptyFieldsFallsBackToStableSummary() {
        MockConfig.BodyRule nullFields =
                new MockConfig.BodyRule(
                        BodyMatchType.MULTIPART_FIELDS, null, null, null, null, null);
        MockConfig.BodyRule emptyFields =
                new MockConfig.BodyRule(
                        BodyMatchType.MULTIPART_FIELDS, null, null, null, null, List.of());
        IndexedEndpoint endpoint = endpoint("POST", "/api/mp-empty", PathType.EXACT, 0, 5);

        AttributionPayload withNull =
                AttributionBuilder.build(
                        new MatchContext(
                                endpoint,
                                branch("n", false, List.of(), List.of(), nullFields, "b"),
                                Map.of()),
                        MatchRequest.ofPathOnly("POST", "/api/mp-empty"));
        AttributionPayload withEmpty =
                AttributionBuilder.build(
                        new MatchContext(
                                endpoint,
                                branch("e", false, List.of(), List.of(), emptyFields, "b"),
                                Map.of()),
                        MatchRequest.ofPathOnly("POST", "/api/mp-empty"));

        assertThat(withNull.matchedBodyRule()).isEqualTo("body multipart");
        assertThat(withEmpty.matchedBodyRule()).isEqualTo("body multipart");
    }

    @Test
    void buildFlowsGroupedBodyRuleThroughAttributionPayloadWithoutSchemaChange() {
        var queryRule = QueryMatcher.CompiledQueryRule.from(
                new MockConfig.QueryRule("tier", QueryMatchType.EXACT, "pro"));
        var headerRule = HeaderMatcher.CompiledHeaderRule.from(
                new MockConfig.HeaderRule("X-Trace", HeaderMatchType.PRESENT, null));
        MockConfig.BodyRule bodyRule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        null,
                        null,
                        null,
                        List.of(
                                List.of(new MockConfig.BodyAssert("$.a", JsonAssertOp.EQ, "\"1\"")),
                                List.of(new MockConfig.BodyAssert("$.b", JsonAssertOp.EXISTS, null))), null);
        IndexedBranch branch =
                branch("branch-d09", false, List.of(queryRule), List.of(headerRule), bodyRule, "d09-body");
        IndexedEndpoint endpoint = endpoint("POST", "/api/d09", PathType.EXACT, 0, 5);
        MatchContext context = new MatchContext(endpoint, branch, Map.of());
        MatchRequest request =
                new MatchRequest("POST", "/api/d09", Map.of("tier", List.of("pro")), Map.of(), null);

        AttributionPayload payload = AttributionBuilder.build(context, request);

        assertThat(payload.matchedBodyRule()).contains(" || ");
        assertThat(payload.matchedQueryRules()).anyMatch(r -> r.contains("query tier"));
        assertThat(payload.matchedHeaderRules()).anyMatch(r -> r.contains("header X-Trace"));
        assertThat(payload.matchedQueryRules()).noneMatch(r -> r.contains("||"));
        assertThat(payload.matchedHeaderRules()).noneMatch(r -> r.contains("||"));
    }

    @Test
    void defaultBranchLabeledExplicitly() {
        IndexedBranch branch = branch("default", true, List.of(), List.of(), null, "fallback-body");
        IndexedEndpoint endpoint = endpoint("GET", "/health", PathType.EXACT, 0, 5);
        MatchContext context = new MatchContext(endpoint, branch, Map.of());
        MatchRequest request = MatchRequest.ofPathOnly("GET", "/health");

        AttributionPayload payload = AttributionBuilder.build(context, request);

        assertThat(payload.defaultBranch()).isTrue();
        assertThat(payload.explanation()).contains("默认分支兜底");
    }

    @Test
    void catchallDetectedSeparatelyFromMatched() {
        IndexedEndpoint catchall = endpoint("ANY", "/**", PathType.WILDCARD, 1, 99);
        IndexedBranch branch = defaultBranch("catch-all");
        MatchContext context = new MatchContext(catchall, branch, Map.of());
        MatchRequest request = MatchRequest.ofPathOnly("GET", "/anything");

        assertThat(AttributionBuilder.isCatchall(catchall)).isTrue();

        IndexedEndpoint specific = endpoint("GET", "/hello", PathType.EXACT, 0, 5);
        assertThat(AttributionBuilder.isCatchall(specific)).isFalse();
    }

    @Test
    void staticExplanationsForFallbackOutcomes() {
        AttributionPayload noMatch =
                AttributionBuilder.buildStatic(LogOutcome.NO_MATCH, "GET", "/missing");
        assertThat(noMatch.explanation()).contains("无接口匹配");

        AttributionPayload global =
                AttributionBuilder.buildStatic(LogOutcome.GLOBAL_FALLBACK, "POST", "/fallback");
        assertThat(global.explanation()).contains("全局兜底");

        AttributionPayload saturated =
                AttributionBuilder.buildStatic(LogOutcome.DELAY_SATURATED, "GET", "/slow");
        assertThat(saturated.explanation()).contains("延迟池饱和");
    }

    @Test
    void summarizeProducesShortLine() {
        AttributionPayload payload =
                new AttributionPayload(
                        "默认分支兜底",
                        "在候选接口中按方法特异性(0)、路径特异性(0)、优先级(5)选中",
                        "精确",
                        List.of(),
                        List.of(),
                        null,
                        true,
                        2L);

        String summary = AttributionBuilder.summarize(payload);

        assertThat(summary).isNotBlank();
        assertThat(summary.length()).isLessThanOrEqualTo(80);
    }

    @Test
    void extendedFaultPrefixCoversTimeoutRstAndMalformed() {
        assertThat(
                        AttributionBuilder.extendedFaultPrefix(
                                MockConfig.FaultMode.TIMEOUT,
                                MockConfig.TimeoutStyle.GATEWAY,
                                null))
                .isEqualTo("扩展故障:timeout/gateway");
        assertThat(
                        AttributionBuilder.extendedFaultPrefix(
                                MockConfig.FaultMode.TIMEOUT, MockConfig.TimeoutStyle.CLOSE, null))
                .isEqualTo("扩展故障:timeout/close");
        assertThat(
                        AttributionBuilder.extendedFaultPrefix(
                                MockConfig.FaultMode.CONNECTION_RESET, null, null))
                .isEqualTo("扩展故障:connection_reset");
        assertThat(
                        AttributionBuilder.extendedFaultPrefix(
                                MockConfig.FaultMode.MALFORMED,
                                null,
                                MockConfig.MalformedPreset.TRUNCATED_BODY))
                .isEqualTo("扩展故障:malformed:truncated_body");
        assertThat(AttributionBuilder.extendedFaultPrefix(null, null, null)).isNull();
    }

    @Test
    void summarizeWithExtendedFaultPrefixesBaseNarrative() {
        AttributionPayload payload =
                new AttributionPayload(
                        null,
                        "在候选接口中按方法特异性(10)、路径特异性(0)、优先级(5)选中",
                        "精确",
                        List.of(),
                        List.of(),
                        null,
                        false,
                        1L);

        String summary =
                AttributionBuilder.summarizeWithExtendedFault(
                        payload,
                        MockConfig.FaultMode.TIMEOUT,
                        MockConfig.TimeoutStyle.GATEWAY,
                        null);

        assertThat(summary).startsWith("扩展故障:timeout/gateway");
        assertThat(summary).contains("方法特异性");
        assertThat(summary.length()).isLessThanOrEqualTo(80);
    }

    private static IndexedEndpoint endpoint(
            String method, String path, PathType pathType, int pathScore, int priority) {
        return new IndexedEndpoint(
                UUID.randomUUID(),
                1L,
                method,
                path,
                pathType,
                null,
                pathScore,
                priority,
                method + ":" + path,
                List.of(defaultBranch("default")));
    }

    private static IndexedBranch defaultBranch(String body) {
        return branch(UUID.randomUUID().toString(), true, List.of(), List.of(), null, body);
    }

    private static IndexedBranch branch(
            String branchId,
            boolean isDefault,
            List<QueryMatcher.CompiledQueryRule> queryRules,
            List<HeaderMatcher.CompiledHeaderRule> headerRules,
            MockConfig.BodyRule bodyRule,
            String body) {
        return new IndexedBranch(
                branchId,
                0,
                true,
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

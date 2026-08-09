package com.mockboard.engine.script;

import com.mockboard.dispatch.RequestBodyReader;
import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.HeaderMatcher;
import com.mockboard.engine.matching.HeaderMatchType;
import com.mockboard.engine.matching.IndexedBranch;
import com.mockboard.engine.matching.IndexedEndpoint;
import com.mockboard.engine.matching.JsonSemanticMode;
import com.mockboard.engine.matching.MatchContext;
import com.mockboard.engine.matching.MatchRequest;
import com.mockboard.engine.matching.PathType;
import com.mockboard.engine.matching.QueryMatchType;
import com.mockboard.engine.matching.QueryMatcher;
import org.graalvm.polyglot.Context;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ScriptRequestContextTest {

    private ObjectMapper objectMapper;
    private GraalJsContextFactory contextFactory;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        contextFactory = new GraalJsContextFactory();
    }

    @Test
    void query_usesFirstValueWhenMultiplePresent() {
        MatchRequest request =
                new MatchRequest(
                        "GET",
                        "/items",
                        Map.of("tag", List.of("first", "second")),
                        Map.of(),
                        null);
        ScriptRequestContext ctx = ScriptRequestContext.of(request, Map.of(), null, false, objectMapper);

        assertThat(evalString(ctx, "request.query.tag")).isEqualTo("first");
    }

    @Test
    void header_isCaseInsensitive() {
        MatchRequest request =
                new MatchRequest(
                        "GET",
                        "/x",
                        Map.of(),
                        Map.of("x-custom-token", "secret"),
                        null);
        ScriptRequestContext ctx = ScriptRequestContext.of(request, Map.of(), null, false, objectMapper);

        assertThat(evalString(ctx, "request.header('X-Custom-Token')")).isEqualTo("secret");
        assertThat(evalString(ctx, "request.header('x-custom-token')")).isEqualTo("secret");
    }

    @Test
    void bodyTruncated_clearsBodyFieldsAndSetsFlag() {
        MatchRequest request = new MatchRequest("POST", "/x", Map.of(), Map.of(), null);
        ScriptRequestContext ctx = ScriptRequestContext.of(request, Map.of(), null, true, objectMapper);

        assertThat(evalBoolean(ctx, "request.bodyTruncated")).isTrue();
        assertThat(evalString(ctx, "request.bodyRaw")).isEmpty();
        assertThat(evalBoolean(ctx, "request.body === null")).isTrue();
    }

    @Test
    void match_includesEndpointBranchVersionAndRuleSummaries() {
        UUID endpointId = UUID.randomUUID();
        var queryRule =
                QueryMatcher.CompiledQueryRule.from(
                        new MockConfig.QueryRule("tier", QueryMatchType.EXACT, "pro"));
        var headerRule =
                HeaderMatcher.CompiledHeaderRule.from(
                        new MockConfig.HeaderRule("X-Trace", HeaderMatchType.PRESENT, null));
        MockConfig.BodyRule bodyRule =
                new MockConfig.BodyRule(BodyMatchType.JSON_PATH, "$.active", JsonSemanticMode.EQUAL, null, null, null);
        IndexedBranch branch =
                new IndexedBranch(
                        "branch-a",
                        0,
                        true,
                        false,
                        List.of(queryRule),
                        List.of(headerRule),
                        bodyRule,
                        null,
                        200,
                        "application/json",
                        List.of(),
                        MockConfig.BodyMode.STATIC,
                        "{}",
                        null,
                null,
                null,
                null);
        IndexedEndpoint endpoint =
                new IndexedEndpoint(
                        endpointId,
                        7L,
                        "POST",
                        "/api/items",
                        PathType.EXACT,
                        null,
                        0,
                        5,
                        endpointId.toString(),
                        List.of(branch));
        MatchContext matchContext = new MatchContext(endpoint, branch, Map.of("id", "42"));
        MatchRequest request =
                new MatchRequest("POST", "/api/items", Map.of("tier", List.of("pro")), Map.of(), null);

        ScriptRequestContext ctx =
                ScriptRequestContext.of(request, Map.of("id", "42"), matchContext, false, objectMapper);

        assertThat(evalString(ctx, "request.match.endpointId")).isEqualTo(endpointId.toString());
        assertThat(evalString(ctx, "request.match.branchId")).isEqualTo("branch-a");
        assertThat(evalNumber(ctx, "request.match.endpointVersion")).isEqualTo(7);
        assertThat(evalString(ctx, "JSON.stringify(request.match.matchedQueryRules)"))
                .contains("tier");
        assertThat(evalString(ctx, "JSON.stringify(request.match.matchedHeaderRules)"))
                .contains("X-Trace");
        assertThat(evalString(ctx, "request.match.matchedBodyRule")).contains("$.active");
        assertThat(evalBoolean(ctx, "request.match.defaultBranch")).isFalse();
        assertThat(evalString(ctx, "request.urlParams.id")).isEqualTo("42");
    }

    @Test
    void body_parsedAsJsonObjectWhenContentTypeAllows() {
        String json = "{\"user\":{\"id\":\"u1\"}}";
        var snapshot =
                new RequestBodyReader.BodySnapshot(json.getBytes(), json, "application/json");
        MatchRequest request = new MatchRequest("POST", "/x", Map.of(), Map.of(), snapshot);
        ScriptRequestContext ctx = ScriptRequestContext.of(request, Map.of(), null, false, objectMapper);

        assertThat(evalString(ctx, "request.body.user.id")).isEqualTo("u1");
        assertThat(evalString(ctx, "request.bodyRaw")).isEqualTo(json);
    }

    @Test
    void requestObject_isDeepFrozen() {
        MatchRequest request = MatchRequest.ofPathOnly("GET", "/frozen");
        ScriptRequestContext ctx = ScriptRequestContext.of(request, Map.of(), null, false, objectMapper);

        assertThat(evalBoolean(ctx, "Object.isFrozen(request)")).isTrue();
        assertThat(evalBoolean(ctx, "Object.isFrozen(request.query)")).isTrue();
        assertThat(evalBoolean(ctx, "Object.isFrozen(request.headers)")).isTrue();
        assertThat(evalBoolean(ctx, "Object.isFrozen(request.urlParams)")).isTrue();
        assertThat(evalBoolean(ctx, "Object.isFrozen(request.match)")).isTrue();
    }

    private String evalString(ScriptRequestContext ctx, String expression) {
        try (Context context = contextFactory.create()) {
            context.eval("js", ctx.buildPreludeScript());
            return context.eval("js", expression).asString();
        }
    }

    private boolean evalBoolean(ScriptRequestContext ctx, String expression) {
        try (Context context = contextFactory.create()) {
            context.eval("js", ctx.buildPreludeScript());
            return context.eval("js", expression).asBoolean();
        }
    }

    private long evalNumber(ScriptRequestContext ctx, String expression) {
        try (Context context = contextFactory.create()) {
            context.eval("js", ctx.buildPreludeScript());
            return context.eval("js", expression).asLong();
        }
    }
}

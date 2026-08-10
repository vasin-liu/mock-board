package com.mockboard.admin;

import com.mockboard.admin.dto.TryMatchRequest;
import com.mockboard.admin.dto.TryMatchResponse;
import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.FallbackConfig;
import com.mockboard.engine.matching.HeaderMatchType;
import com.mockboard.engine.matching.IndexedEndpoint;
import com.mockboard.engine.matching.QueryMatchType;
import com.mockboard.engine.routing.EndpointIndexer;
import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.engine.routing.RoutingTable;
import com.mockboard.logging.AttributionPayload;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Match-only try-match orchestration (D-01..D-07, TRY-05).
 * Constructed with indexer + registry + ObjectMapper + maxBytes only —
 * no DelayScheduler / RequestLogWriter / render beans.
 */
@ExtendWith(MockitoExtension.class)
class TryMatchServiceTest {

    private static final int MAX_BYTES = 64;
    private static final int NEAR_MISS_LIMIT_K = 5;

    @Mock
    private RouteRegistry routeRegistry;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private TryMatchService service;

    @BeforeEach
    void setUp() {
        service = new TryMatchService(routeRegistry, objectMapper, MAX_BYTES, NEAR_MISS_LIMIT_K);
    }

    @Test
    void draftScope_matchingSample_returnsHitWithAttribution() {
        MockConfig.ResponseBranch hit = branch("fail", "失败", true, false, 200);
        MockConfig.ResponseBranch def = branch("ok", "成功", true, true, 200);
        MockConfig config = new MockConfig("draft", List.of(hit, def), null, null, null, null, null);

        TryMatchRequest request = new TryMatchRequest(
                sample("POST", "/pay/notify", null, Map.of("content-type", "application/json"), "{\"x\":1}"),
                "draft",
                new TryMatchRequest.Draft("POST", "/pay/notify", 5, config),
                null);

        TryMatchResponse response = service.evaluate(request);

        assertThat(response.matched()).isTrue();
        assertThat(response.scopeUsed()).isEqualTo("draft");
        assertThat(response.branchId()).isEqualTo("fail");
        assertThat(response.branchListIndex()).isEqualTo(0);
        assertThat(response.branchName()).isEqualTo("失败");
        assertThat(response.defaultBranch()).isFalse();
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.attribution()).isNotNull();
        assertThat(response.attribution().scoringNarrative()).isNotBlank();
        assertThat(response.warnings()).isEmpty();
        // Winner is sole non-default → no runner-ups
        assertThat(response.nearMisses()).as("D-02 empty when no non-winning candidates").isEmpty();
    }

    @Test
    void draftScope_pathMismatch_returnsNoMatchAttribution() {
        MockConfig.ResponseBranch def = branch("ok", "成功", true, true, 200);
        MockConfig config = new MockConfig("draft", List.of(def), null, null, null, null, null);

        TryMatchRequest request = new TryMatchRequest(
                sample("POST", "/other/path", null, null, null),
                "draft",
                new TryMatchRequest.Draft("POST", "/pay/notify", 5, config),
                null);

        TryMatchResponse response = service.evaluate(request);

        assertThat(response.matched()).isFalse();
        assertThat(response.scopeUsed()).isEqualTo("draft");
        assertThat(response.branchId()).isNull();
        AttributionPayload attribution = response.attribution();
        assertThat(attribution).isNotNull();
        assertThat(attribution.explanation()).contains("无接口匹配");
        assertThat(attribution.explanation()).contains("POST");
        assertThat(attribution.explanation()).contains("/other/path");
    }

    @Test
    void endpointScope_filtersRegistryToEndpointId() {
        UUID targetId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        UUID siblingId = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");

        MockConfig.ResponseBranch targetDef = branch("target-def", "目标", true, true, 201);
        MockConfig.ResponseBranch siblingDef = branch("sibling-def", "兄弟", true, true, 202);
        MockConfig targetConfig =
                new MockConfig("t", List.of(targetDef), null, null, null, null, null);
        MockConfig siblingConfig =
                new MockConfig("s", List.of(siblingDef), null, null, null, null, null);

        IndexedEndpoint target =
                EndpointIndexer.index(targetId, 1L, "GET", "/shared", 1, targetConfig).orElseThrow();
        IndexedEndpoint sibling =
                EndpointIndexer.index(siblingId, 1L, "GET", "/shared", 100, siblingConfig).orElseThrow();

        RoutingTable live =
                new RoutingTable(List.of(sibling, target), new FallbackConfig(null, null, null), objectMapper);
        when(routeRegistry.current()).thenReturn(live);

        TryMatchRequest request = new TryMatchRequest(
                sample("GET", "/shared", null, null, null),
                "endpoint",
                null,
                targetId);

        TryMatchResponse response = service.evaluate(request);

        assertThat(response.matched()).isTrue();
        assertThat(response.scopeUsed()).isEqualTo("endpoint");
        assertThat(response.endpointId()).isEqualTo(targetId);
        assertThat(response.branchId()).isEqualTo("target-def");
        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(response.attribution()).isNotNull();
    }

    @Test
    void sampleBodyLargerThanMaxBytes_throwsChineseSizeLimit() {
        String oversized = "x".repeat(MAX_BYTES + 1);
        assertThat(oversized.getBytes(StandardCharsets.UTF_8).length).isGreaterThan(MAX_BYTES);

        MockConfig.ResponseBranch def = branch("ok", null, true, true, 200);
        MockConfig config = new MockConfig("d", List.of(def), null, null, null, null, null);

        TryMatchRequest request = new TryMatchRequest(
                sample("POST", "/pay/notify", null, null, oversized),
                "draft",
                new TryMatchRequest.Draft("POST", "/pay/notify", 5, config),
                null);

        assertThatThrownBy(() -> service.evaluate(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("试匹配请求体超过大小限制")
                .hasMessageContaining(String.valueOf(MAX_BYTES));
    }

    @Test
    void missingSampleMethodOrPath_throwsChineseMissingField() {
        MockConfig.ResponseBranch def = branch("ok", null, true, true, 200);
        MockConfig config = new MockConfig("d", List.of(def), null, null, null, null, null);
        TryMatchRequest.Draft draft = new TryMatchRequest.Draft("POST", "/pay/notify", 5, config);

        assertThatThrownBy(() ->
                        service.evaluate(new TryMatchRequest(
                                sample(null, "/pay/notify", null, null, null), "draft", draft, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("试匹配样本缺少 method 或 path");

        assertThatThrownBy(() ->
                        service.evaluate(new TryMatchRequest(
                                sample("POST", "  ", null, null, null), "draft", draft, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("试匹配样本缺少 method 或 path");

        assertThatThrownBy(() ->
                        service.evaluate(new TryMatchRequest(
                                sample("POST", "/pay/notify", null, null, null), "draft", null, null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void draftWithQueryRule_selectsMatchingBranch() {
        MockConfig.ResponseBranch hit = new MockConfig.ResponseBranch(
                "pro",
                "专业版",
                true,
                null,
                false,
                List.of(new MockConfig.QueryRule("tier", QueryMatchType.EXACT, "pro")),
                List.of(),
                null,
                200,
                null,
                null,
                null,
                "pro-body",
                null,
                null,
                null,
                null);
        MockConfig.ResponseBranch def = branch("default", "默认", true, true, 200);
        MockConfig config = new MockConfig("q", List.of(hit, def), null, null, null, null, null);

        TryMatchRequest request = new TryMatchRequest(
                sample("GET", "/api/tier", Map.of("tier", List.of("pro")), null, null),
                "draft",
                new TryMatchRequest.Draft("GET", "/api/tier", 5, config),
                null);

        TryMatchResponse response = service.evaluate(request);

        assertThat(response.matched()).isTrue();
        assertThat(response.branchId()).isEqualTo("pro");
        assertThat(response.defaultBranch()).isFalse();
        assertThat(response.attribution().matchedQueryRules()).isNotEmpty();
    }

    @Test
    void draftScope_headerExactMatch_returnsHitWithAttribution() {
        // Unnamed branch (UI default) — resolveBranchName must tolerate null name
        MockConfig.ResponseBranch hit =
                new MockConfig.ResponseBranch(
                        "hdr",
                        null,
                        true,
                        null,
                        false,
                        List.of(),
                        List.of(new MockConfig.HeaderRule("test", HeaderMatchType.EXACT, "123")),
                        null,
                        200,
                        null,
                        null,
                        null,
                        "hit",
                        null,
                        null,
                        null,
                        null);
        MockConfig.ResponseBranch def = branch("default", "默认", true, true, 200);
        MockConfig config = new MockConfig("h", List.of(hit, def), null, null, null, null, null);

        TryMatchRequest request = new TryMatchRequest(
                sample("GET", "/imex-rt", null, Map.of("test", "123"), null),
                "draft",
                new TryMatchRequest.Draft("GET", "/imex-rt", 5, config),
                null);

        TryMatchResponse response = service.evaluate(request);

        assertThat(response.matched()).isTrue();
        assertThat(response.branchId()).isEqualTo("hdr");
        assertThat(response.branchName()).isNull();
        assertThat(response.defaultBranch()).isFalse();
        assertThat(response.attribution().matchedHeaderRules()).isNotEmpty();
    }

    @Test
    void draftScope_headerExactWithNullRuleValue_doesNotThrow_fallsToDefault() {
        MockConfig.ResponseBranch incomplete =
                new MockConfig.ResponseBranch(
                        "bad",
                        "缺值",
                        true,
                        null,
                        false,
                        List.of(),
                        List.of(new MockConfig.HeaderRule("test", HeaderMatchType.EXACT, null)),
                        null,
                        200,
                        null,
                        null,
                        null,
                        "bad",
                        null,
                        null,
                        null,
                        null);
        MockConfig.ResponseBranch def = branch("default", "默认", true, true, 200);
        MockConfig config = new MockConfig("h", List.of(incomplete, def), null, null, null, null, null);

        TryMatchRequest request = new TryMatchRequest(
                sample("GET", "/imex-rt", null, Map.of("test", "123"), null),
                "draft",
                new TryMatchRequest.Draft("GET", "/imex-rt", 5, config),
                null);

        TryMatchResponse response = service.evaluate(request);

        assertThat(response.matched()).isTrue();
        assertThat(response.branchId()).isEqualTo("default");
        assertThat(response.defaultBranch()).isTrue();
    }

    // --- Phase 21 Wave 3 — nearMisses on evaluate (D-01/D-02/D-04) ---

    @Test
    void evaluate_hit_returnsNearMissesCappedAtK() {
        // Winner matches; 6 failing runner-ups → capped at K=5; winner excluded (D-02/D-04).
        MockConfig.ResponseBranch winner =
                queryBranch("winner", "命中", false, List.of());
        List<MockConfig.ResponseBranch> branches = new java.util.ArrayList<>();
        branches.add(winner);
        for (int i = 0; i < 6; i++) {
            branches.add(queryBranch(
                    "runner-" + i,
                    "接近" + i,
                    false,
                    List.of(new MockConfig.QueryRule("status", QueryMatchType.EXACT, "vip-" + i))));
        }
        branches.add(branch("default", "默认", true, true, 200));
        MockConfig config = new MockConfig("hit-nm", branches, null, null, null, null, null);

        TryMatchRequest request = new TryMatchRequest(
                sample("GET", "/api/near-hit", Map.of("status", List.of("ok")), null, null),
                "draft",
                new TryMatchRequest.Draft("GET", "/api/near-hit", 5, config),
                null);

        TryMatchResponse response = service.evaluate(request);

        assertThat(response.matched()).isTrue();
        assertThat(response.branchId()).isEqualTo("winner");
        assertThat(response.nearMisses()).isNotNull();
        assertThat(response.nearMisses()).hasSizeLessThanOrEqualTo(NEAR_MISS_LIMIT_K);
        assertThat(response.nearMisses()).isNotEmpty();
        assertThat(response.nearMisses())
                .extracting(c -> c.branchId())
                .doesNotContain("winner")
                .doesNotContain("default");
    }

    @Test
    void evaluate_miss_returnsNearMissesCappedAtK() {
        // Draft Stage-1 path miss still diagnoses scoped non-default branches (Pitfall 6).
        MockConfig.ResponseBranch almost =
                queryBranch(
                        "almost",
                        "接近",
                        false,
                        List.of(new MockConfig.QueryRule("status", QueryMatchType.EXACT, "vip")));
        MockConfig.ResponseBranch def = branch("default", "默认", true, true, 200);
        MockConfig config = new MockConfig("miss-nm", List.of(almost, def), null, null, null, null, null);

        TryMatchRequest request = new TryMatchRequest(
                sample("GET", "/other/path", Map.of("status", List.of("guest")), null, null),
                "draft",
                new TryMatchRequest.Draft("GET", "/api/near-miss", 5, config),
                null);

        TryMatchResponse response = service.evaluate(request);

        assertThat(response.matched()).isFalse();
        assertThat(response.branchId()).isNull();
        assertThat(response.nearMisses()).isNotNull();
        assertThat(response.nearMisses()).hasSizeLessThanOrEqualTo(NEAR_MISS_LIMIT_K);
        assertThat(response.nearMisses()).isNotEmpty();
        assertThat(response.nearMisses().getFirst().branchId()).isEqualTo("almost");
        assertThat(response.nearMisses().getFirst().failedQuery()).isNotEmpty();
    }

    @Test
    void evaluate_emptyNearMissesWhenNoNonWinningCandidates() {
        // Only default → no near-miss candidates
        MockConfig.ResponseBranch def = branch("ok", "成功", true, true, 200);
        MockConfig config = new MockConfig("only-def", List.of(def), null, null, null, null, null);

        TryMatchResponse onlyDefault =
                service.evaluate(new TryMatchRequest(
                        sample("POST", "/pay/notify", null, null, null),
                        "draft",
                        new TryMatchRequest.Draft("POST", "/pay/notify", 5, config),
                        null));
        assertThat(onlyDefault.nearMisses()).as("only default").isEmpty();

        // Live Stage-1 miss → empty endpoints policy (RESEARCH Q1)
        when(routeRegistry.current())
                .thenReturn(new RoutingTable(List.of(), new FallbackConfig(null, null, null), objectMapper));
        TryMatchResponse liveMiss =
                service.evaluate(new TryMatchRequest(
                        sample("GET", "/no-such-live", null, null, null), "live", null, null));
        assertThat(liveMiss.matched()).isFalse();
        assertThat(liveMiss.nearMisses()).as("live Stage-1 miss empty").isEmpty();
    }

    @Test
    void serviceConstructedWithoutRequestLogWriterDelaySchedulerOrRenderBeans() {
        // D-01/NEAR-03: evaluate-only; near-miss must not introduce RequestLogWriter /
        // DelayScheduler / script/template render beans.
        assertThat(service).isNotNull();
        for (var ctor : TryMatchService.class.getDeclaredConstructors()) {
            for (Class<?> param : ctor.getParameterTypes()) {
                String name = param.getName();
                assertThat(name)
                        .as("D-01 no RequestLogWriter/DelayScheduler/render in ctor")
                        .doesNotContain("RequestLogWriter")
                        .doesNotContain("DelayScheduler")
                        .doesNotContain("Script")
                        .doesNotContain("Template")
                        .doesNotContain("Handlebars");
            }
        }
        assertThat(TryMatchService.class.getDeclaredConstructors())
                .anySatisfy(ctor -> assertThat(ctor.getParameterCount()).isEqualTo(4));
    }

    private static TryMatchRequest.Sample sample(
            String method,
            String path,
            Map<String, List<String>> query,
            Map<String, String> headers,
            String body) {
        return new TryMatchRequest.Sample(method, path, query, headers, body, null);
    }

    private static MockConfig.ResponseBranch branch(
            String id, String name, boolean enabled, boolean isDefault, Integer statusCode) {
        return new MockConfig.ResponseBranch(
                id,
                name,
                enabled,
                null,
                isDefault,
                List.of(),
                List.of(),
                null,
                statusCode,
                null,
                null,
                null,
                "body-" + id,
                null,
                null,
                null,
                null);
    }

    private static MockConfig.ResponseBranch queryBranch(
            String id, String name, boolean isDefault, List<MockConfig.QueryRule> queryRules) {
        return new MockConfig.ResponseBranch(
                id,
                name,
                true,
                null,
                isDefault,
                queryRules,
                List.of(),
                null,
                200,
                null,
                null,
                null,
                "body-" + id,
                null,
                null,
                null,
                null);
    }
}

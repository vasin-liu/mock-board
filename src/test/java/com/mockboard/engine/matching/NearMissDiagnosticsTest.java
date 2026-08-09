package com.mockboard.engine.matching;

import com.mockboard.admin.dto.NearMissCandidate;
import com.mockboard.dispatch.RequestBodyReader;
import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * NearMissDiagnostics ranking / K-cap / winner exclusion (D-04, D-05, D-11, NEAR-04).
 */
class NearMissDiagnosticsTest {

    /** Server-enforced candidate budget (D-04). */
    static final int NEAR_MISS_LIMIT_K = 5;

    /** Specificity ε for diagnostic distance tie-break (RESEARCH discretion / CONTEXT D-05). */
    static final double EPSILON = 0.001;

    private final tools.jackson.databind.ObjectMapper objectMapper = JsonMapper.builder().build();

    @Test
    void capsCandidatesAtKAfterSort() {
        UUID endpointId = UUID.randomUUID();
        List<IndexedBranch> branches = new ArrayList<>();
        // 6 non-default enabled candidates with increasing query failures (distance)
        for (int i = 0; i < 6; i++) {
            List<QueryMatcher.CompiledQueryRule> rules = new ArrayList<>();
            for (int r = 0; r <= i; r++) {
                rules.add(QueryMatcher.CompiledQueryRule.from(
                        new MockConfig.QueryRule("q" + r, QueryMatchType.EXACT, "need")));
            }
            branches.add(branch("b" + i, i, true, false, rules, List.of(), null));
        }
        branches.add(branch("default", 99, true, true, List.of(), List.of(), null));

        IndexedEndpoint endpoint = endpoint(endpointId, branches);
        MatchRequest request = request(Map.of(), Map.of(), null);

        List<NearMissCandidate> near =
                NearMissDiagnostics.analyze(
                        List.of(endpoint), request, null, objectMapper, NEAR_MISS_LIMIT_K, null);

        assertThat(near).hasSize(NEAR_MISS_LIMIT_K);
        assertThat(near).extracting(NearMissCandidate::branchId)
                .containsExactly("b0", "b1", "b2", "b3", "b4");
    }

    @Test
    void ranksByFailedRuleDistanceMinusEpsilonSpecificityThenBranchOrder() {
        UUID endpointId = UUID.randomUUID();
        // fewerFails: 1 query fail, low specificity
        IndexedBranch fewerFails = branch(
                "fewer",
                0,
                true,
                false,
                List.of(QueryMatcher.CompiledQueryRule.from(
                        new MockConfig.QueryRule("status", QueryMatchType.EXACT, "vip"))),
                List.of(),
                null);
        // moreFails: 2 query fails, higher specificity (still loses on +1 failure)
        IndexedBranch moreFails = branch(
                "more",
                1,
                true,
                false,
                List.of(
                        QueryMatcher.CompiledQueryRule.from(
                                new MockConfig.QueryRule("status", QueryMatchType.EXACT, "vip")),
                        QueryMatcher.CompiledQueryRule.from(
                                new MockConfig.QueryRule("tier", QueryMatchType.EXACT, "gold")),
                        QueryMatcher.CompiledQueryRule.from(
                                new MockConfig.QueryRule("region", QueryMatchType.EXACT, "cn"))),
                List.of(),
                null);
        // equalFailsHighSpec: 1 query fail but more rules (higher specificity → slightly lower distance)
        IndexedBranch equalFailsHighSpec = branch(
                "high-spec",
                2,
                true,
                false,
                List.of(
                        QueryMatcher.CompiledQueryRule.from(
                                new MockConfig.QueryRule("status", QueryMatchType.EXACT, "vip")),
                        QueryMatcher.CompiledQueryRule.from(
                                new MockConfig.QueryRule("ok", QueryMatchType.PRESENT, null))),
                List.of(),
                null);

        IndexedEndpoint endpoint =
                endpoint(endpointId, List.of(fewerFails, moreFails, equalFailsHighSpec));
        // status missing → all fail status; ok present → high-spec only has 1 fail
        MatchRequest request = request(Map.of("ok", List.of("1")), Map.of(), null);

        List<NearMissCandidate> near =
                NearMissDiagnostics.analyze(
                        List.of(endpoint), request, null, objectMapper, 5, null);

        assertThat(near).extracting(NearMissCandidate::branchId)
                .containsExactly("high-spec", "fewer", "more");

        double fewerDistance = 1 - EPSILON * BranchScorer.specificityScore(fewerFails);
        double moreDistance = 2 - EPSILON * BranchScorer.specificityScore(moreFails);
        assertThat(fewerDistance).as("D-05: +1 failure always beats specificity").isLessThan(moreDistance);
        assertThat(EPSILON).isEqualTo(NearMissDiagnostics.EPSILON);
    }

    @Test
    void excludesWinningBranchIdFromCandidates() {
        UUID endpointId = UUID.randomUUID();
        IndexedBranch vip = branch("vip", 0, true, false, List.of(), List.of(), null);
        IndexedBranch a = branch(
                "a",
                1,
                true,
                false,
                List.of(QueryMatcher.CompiledQueryRule.from(
                        new MockConfig.QueryRule("x", QueryMatchType.EXACT, "1"))),
                List.of(),
                null);
        IndexedBranch b = branch(
                "b",
                2,
                true,
                false,
                List.of(QueryMatcher.CompiledQueryRule.from(
                        new MockConfig.QueryRule("y", QueryMatchType.EXACT, "1"))),
                List.of(),
                null);

        IndexedEndpoint endpoint = endpoint(endpointId, List.of(vip, a, b));
        MatchRequest request = request(Map.of(), Map.of(), null);

        List<NearMissCandidate> near =
                NearMissDiagnostics.analyze(
                        List.of(endpoint), request, "vip", objectMapper, 5, null);

        assertThat(near).extracting(NearMissCandidate::branchId).doesNotContain("vip");
        assertThat(near).extracting(NearMissCandidate::branchId).containsExactlyInAnyOrder("a", "b");
    }

    @Test
    void draftOrEndpoint_stage1PathMiss_stillDiagnosesScopedBranches() {
        UUID endpointId = UUID.randomUUID();
        IndexedBranch almost = branch(
                "almost",
                0,
                true,
                false,
                List.of(QueryMatcher.CompiledQueryRule.from(
                        new MockConfig.QueryRule("status", QueryMatchType.EXACT, "vip"))),
                List.of(),
                null);
        IndexedBranch def = branch("default", 1, true, true, List.of(), List.of(), null);

        // Scoped draft/endpoint table still has the endpoint even when Stage-1 path missed
        IndexedEndpoint endpoint = endpoint(endpointId, List.of(almost, def));
        MatchRequest request = request(Map.of("status", List.of("guest")), Map.of(), null);

        List<NearMissCandidate> near =
                NearMissDiagnostics.analyze(
                        List.of(endpoint), request, null, objectMapper, 5, null);

        assertThat(near).as("Pitfall 6 / D-04 scoped diagnose on path miss").isNotEmpty();
        assertThat(near.getFirst().branchId()).isEqualTo("almost");
        assertThat(near.getFirst().failedQuery()).isNotEmpty();
    }

    @Test
    void liveScope_stage1Miss_returnsEmptyNearMissList() {
        // Caller (TryMatchService) passes empty endpoints on live Stage-1 miss (RESEARCH Q1)
        List<NearMissCandidate> near =
                NearMissDiagnostics.analyze(
                        List.of(),
                        request(Map.of(), Map.of(), null),
                        null,
                        objectMapper,
                        5,
                        null);

        assertThat(near).as("live Stage-1 miss empty").isEmpty();
    }

    @Test
    void booleanWinnerGolden_flippingOneFailingAssertMakesThatBranchWin_nearMissDoesNotAlter() {
        // Branch with one failing JSON_ASSERT vs empty-rules catch-all
        MockConfig.BodyAssert failing =
                new MockConfig.BodyAssert("$.tier", JsonAssertOp.EQ, "\"gold\"");
        MockConfig.BodyRule bodyRule =
                new MockConfig.BodyRule(BodyMatchType.JSON_ASSERT, null, null, List.of(failing), null, null);

        IndexedBranch vip = branch("vip", 0, true, false, List.of(), List.of(), bodyRule);
        IndexedBranch catchAll = branch("catch-all", 1, true, false, List.of(), List.of(), null);
        IndexedBranch def = branch("default", 2, true, true, List.of(), List.of(), null);
        IndexedEndpoint endpoint = endpoint(UUID.randomUUID(), List.of(vip, catchAll, def));

        MatchRequest missVip =
                request(Map.of(), Map.of(), "{\"tier\":\"silver\"}");
        Optional<IndexedBranch> before =
                BranchSelector.select(endpoint, missVip, objectMapper);
        assertThat(before).isPresent();
        assertThat(before.get().branchId()).isEqualTo("catch-all");

        // Near-miss ranking must not change boolean winner
        List<NearMissCandidate> near =
                NearMissDiagnostics.analyze(
                        List.of(endpoint), missVip, before.get().branchId(), objectMapper, 5, null);
        assertThat(near).extracting(NearMissCandidate::branchId).contains("vip");
        Optional<IndexedBranch> still =
                BranchSelector.select(endpoint, missVip, objectMapper);
        assertThat(still.get().branchId())
                .as("NEAR-04: analyze does not alter BranchSelector winner")
                .isEqualTo("catch-all");

        // Flip assert to pass → vip becomes boolean winner
        MockConfig.BodyAssert passing =
                new MockConfig.BodyAssert("$.tier", JsonAssertOp.EQ, "\"silver\"");
        MockConfig.BodyRule passRule =
                new MockConfig.BodyRule(BodyMatchType.JSON_ASSERT, null, null, List.of(passing), null, null);
        IndexedBranch vipPass = branch("vip", 0, true, false, List.of(), List.of(), passRule);
        IndexedEndpoint afterEndpoint =
                endpoint(endpoint.endpointId(), List.of(vipPass, catchAll, def));
        Optional<IndexedBranch> after =
                BranchSelector.select(afterEndpoint, missVip, objectMapper);
        assertThat(after.get().branchId())
                .as("golden: flip one assert → boolean winner becomes vip")
                .isEqualTo("vip");
    }

    @Test
    void multipartFieldsBodyCostCountsFailedFieldDetails() {
        // Two failing multipart field rules → bodyCost=2 (RESEARCH A1), not flat 1
        MockConfig.BodyRule twoFails = new MockConfig.BodyRule(
                BodyMatchType.MULTIPART_FIELDS,
                null,
                null,
                null,
                null,
                List.of(
                        new MockConfig.MultipartFieldRule("token", MultipartFieldOp.EQUALS, "abc"),
                        new MockConfig.MultipartFieldRule("file", MultipartFieldOp.FILENAME_EQUALS, "a.pdf")));
        MockConfig.BodyRule oneFail = new MockConfig.BodyRule(
                BodyMatchType.MULTIPART_FIELDS,
                null,
                null,
                null,
                null,
                List.of(new MockConfig.MultipartFieldRule("token", MultipartFieldOp.EQUALS, "abc")));

        IndexedBranch two = branch("two-fail", 0, true, false, List.of(), List.of(), twoFails);
        IndexedBranch one = branch("one-fail", 1, true, false, List.of(), List.of(), oneFail);
        IndexedEndpoint endpoint = endpoint(UUID.randomUUID(), List.of(two, one));

        RequestBodyReader.BodySnapshot snap = new RequestBodyReader.BodySnapshot(
                null,
                null,
                "multipart/form-data; boundary=x",
                List.of(
                        new RequestBodyReader.BodySnapshot.MultipartPartView(
                                "token", false, null, "wrong", false),
                        new RequestBodyReader.BodySnapshot.MultipartPartView(
                                "file", true, "b.pdf", null, false)),
                false,
                null);
        MatchRequest req = new MatchRequest("GET", "/test", Map.of(), Map.of(), snap);

        List<NearMissCandidate> near =
                NearMissDiagnostics.analyze(List.of(endpoint), req, null, objectMapper, 5, null);

        assertThat(near).hasSize(2);
        NearMissCandidate oneCand =
                near.stream().filter(c -> "one-fail".equals(c.branchId())).findFirst().orElseThrow();
        NearMissCandidate twoCand =
                near.stream().filter(c -> "two-fail".equals(c.branchId())).findFirst().orElseThrow();
        assertThat(oneCand.failedBody()).hasSize(1);
        assertThat(twoCand.failedBody()).hasSize(2);
        assertThat(twoCand.distance())
                .as("MULTIPART_FIELDS bodyCost = failedBody.size() like JSON_ASSERT")
                .isGreaterThan(oneCand.distance() + 0.5);
        assertThat(near.getFirst().branchId()).isEqualTo("one-fail");
    }

    @Test
    void resolvesBranchNameFromDraftConfig() {
        UUID endpointId = UUID.randomUUID();
        IndexedBranch almost = branch(
                "almost",
                0,
                true,
                false,
                List.of(QueryMatcher.CompiledQueryRule.from(
                        new MockConfig.QueryRule("status", QueryMatchType.EXACT, "vip"))),
                List.of(),
                null);
        IndexedEndpoint endpoint = endpoint(endpointId, List.of(almost));
        MockConfig.ResponseBranch named =
                new MockConfig.ResponseBranch(
                        "almost",
                        "接近命中",
                        true,
                        null,
                        false,
                        List.of(),
                        List.of(),
                        null,
                        200,
                        null,
                        null,
                        null,
                        "body",
                        null,
                        null,
                        null,
                        null);
        MockConfig draft = new MockConfig("draft", List.of(named), null, null, null, null, null);

        List<NearMissCandidate> near =
                NearMissDiagnostics.analyze(
                        List.of(endpoint),
                        request(Map.of(), Map.of(), null),
                        null,
                        objectMapper,
                        5,
                        draft);

        assertThat(near).hasSize(1);
        assertThat(near.getFirst().branchName()).isEqualTo("接近命中");
    }

    private static IndexedEndpoint endpoint(UUID endpointId, List<IndexedBranch> branches) {
        return new IndexedEndpoint(
                endpointId,
                1L,
                "GET",
                "/test",
                PathType.EXACT,
                null,
                0,
                5,
                endpointId.toString(),
                branches);
    }

    private static MatchRequest request(
            Map<String, List<String>> queryParams, Map<String, String> headers, String body) {
        RequestBodyReader.BodySnapshot snapshot =
                body != null
                        ? new RequestBodyReader.BodySnapshot(
                                body.getBytes(), body, "application/json")
                        : null;
        return new MatchRequest("GET", "/test", queryParams, headers, snapshot);
    }

    private static IndexedBranch branch(
            String branchId,
            int listIndex,
            boolean enabled,
            boolean isDefault,
            List<QueryMatcher.CompiledQueryRule> queryRules,
            List<HeaderMatcher.CompiledHeaderRule> headerRules,
            MockConfig.BodyRule bodyRule) {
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
                "body-" + branchId,
                null,
                null,
                null,
                null);
    }
}

package com.mockboard.engine.matching;

import com.mockboard.admin.dto.FailedAssertDetail;
import com.mockboard.admin.dto.NearMissCandidate;
import com.mockboard.domain.MockConfig;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Panel-only near-miss ranking for try-match evaluate (NEAR-01, D-04, D-05).
 *
 * <p>{@code distance} is diagnostic sort order only — never fed into {@link BranchSelector}
 * and never an engine match score (NEAR-04, D-03).
 */
public final class NearMissDiagnostics {

    /**
     * Specificity ε so integer failure counts dominate distance (CONTEXT D-05 / RESEARCH).
     * Max specificity is hundreds ⇒ ε * score &lt; 1, so +1 failure never loses to specificity.
     */
    public static final double EPSILON = 0.001;

    private NearMissDiagnostics() {
    }

    /**
     * Rank enabled non-default non-winning branches on the scoped endpoints, then cap at {@code limit}.
     *
     * <p>Caller controls Stage-1 miss policy: live Stage-1 miss should pass an empty endpoint list;
     * draft/endpoint path miss still passes the scoped endpoint so Q/H/B failures remain visible.
     *
     * @param endpoints           scoped table endpoints (may be empty)
     * @param request             normalized match request
     * @param winnerBranchId      boolean winner branch id, or {@code null} on miss
     * @param objectMapper        Jackson mapper for body diagnose
     * @param limit               server K budget (typically 5); {@code <= 0} → empty
     * @param draftConfigForNames optional draft config to resolve {@code branchName}
     */
    public static List<NearMissCandidate> analyze(
            List<IndexedEndpoint> endpoints,
            MatchRequest request,
            String winnerBranchId,
            ObjectMapper objectMapper,
            int limit,
            MockConfig draftConfigForNames) {
        if (endpoints == null || endpoints.isEmpty() || limit <= 0) {
            return List.of();
        }
        MatchRequest req = request != null
                ? request
                : MatchRequest.ofPathOnly("GET", "/");
        Map<String, String> branchNames = branchNameIndex(draftConfigForNames);

        List<Scored> scored = new ArrayList<>();
        for (IndexedEndpoint endpoint : endpoints) {
            if (endpoint == null || endpoint.branches() == null) {
                continue;
            }
            for (IndexedBranch branch : endpoint.branches()) {
                if (branch == null || !branch.enabled() || branch.isDefault()) {
                    continue;
                }
                if (winnerBranchId != null && winnerBranchId.equals(branch.branchId())) {
                    continue;
                }
                scored.add(score(endpoint.endpointId(), branch, req, objectMapper, branchNames));
            }
        }

        Comparator<Scored> byDistanceThenBranchOrder =
                Comparator.comparingDouble(Scored::distance)
                        .thenComparing(Scored::branch, BranchScorer.BRANCH_ORDER);

        return scored.stream()
                .sorted(byDistanceThenBranchOrder)
                .limit(limit)
                .map(Scored::candidate)
                .toList();
    }

    private static Scored score(
            UUID endpointId,
            IndexedBranch branch,
            MatchRequest request,
            ObjectMapper objectMapper,
            Map<String, String> branchNames) {
        List<String> failedQuery =
                QueryMatcher.failedRules(branch.queryRules(), request.queryParams());
        List<String> failedHeader =
                HeaderMatcher.failedRules(branch.headerRules(), request.headers());
        List<FailedAssertDetail> failedBody = diagnoseBody(branch, request, objectMapper);
        int bodyCost = bodyCost(branch.bodyRule(), failedBody);
        double distance =
                failedQuery.size()
                        + failedHeader.size()
                        + bodyCost
                        - EPSILON * BranchScorer.specificityScore(branch);
        String name = branchNames.get(branch.branchId());
        NearMissCandidate candidate = new NearMissCandidate(
                endpointId,
                branch.branchId(),
                name,
                branch.listIndex(),
                distance,
                failedQuery,
                failedHeader,
                failedBody);
        return new Scored(branch, distance, candidate);
    }

    private static List<FailedAssertDetail> diagnoseBody(
            IndexedBranch branch, MatchRequest request, ObjectMapper objectMapper) {
        MockConfig.BodyRule rule = branch.bodyRule();
        if (rule == null) {
            return List.of();
        }
        return BodyMatcher.diagnose(rule, request.bodySnapshot(), objectMapper, branch.bodyRegexPattern());
    }

    /**
     * Body cost for distance: JSON_ASSERT / MULTIPART_FIELDS use failed detail count;
     * other failing body types count as 1 (D-05 / RESEARCH A1).
     */
    private static int bodyCost(MockConfig.BodyRule rule, List<FailedAssertDetail> failedBody) {
        if (rule == null || failedBody == null || failedBody.isEmpty()) {
            return 0;
        }
        if (rule.type() == BodyMatchType.JSON_ASSERT || rule.type() == BodyMatchType.MULTIPART_FIELDS) {
            return failedBody.size();
        }
        return 1;
    }

    private static Map<String, String> branchNameIndex(MockConfig draft) {
        if (draft == null || draft.responses() == null || draft.responses().isEmpty()) {
            return Map.of();
        }
        Map<String, String> names = new HashMap<>();
        for (MockConfig.ResponseBranch response : draft.responses()) {
            if (response != null && response.id() != null && response.name() != null) {
                names.put(response.id(), response.name());
            }
        }
        return names;
    }

    private record Scored(IndexedBranch branch, double distance, NearMissCandidate candidate) {
        Scored {
            Objects.requireNonNull(branch);
            Objects.requireNonNull(candidate);
        }
    }
}

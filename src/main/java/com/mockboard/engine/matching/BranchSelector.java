package com.mockboard.engine.matching;

import com.mockboard.dispatch.RequestBodyReader.BodySnapshot;
import tools.jackson.databind.ObjectMapper;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Stage-2 branch selection within a matched endpoint (D-07/D-08/D-15/D-16).
 */
public final class BranchSelector {

    private BranchSelector() {
    }

    public static Optional<IndexedBranch> select(
            IndexedEndpoint endpoint, MatchRequest request, ObjectMapper objectMapper) {
        List<IndexedBranch> enabled =
                endpoint.branches().stream().filter(IndexedBranch::enabled).toList();
        if (enabled.isEmpty()) {
            return Optional.empty();
        }

        Comparator<IndexedBranch> order = BranchScorer.BRANCH_ORDER;
        Optional<IndexedBranch> winner = enabled.stream()
                .filter(branch -> !branch.isDefault())
                .filter(branch -> matchesBranch(branch, request, objectMapper))
                .min(order);

        if (winner.isPresent()) {
            return winner;
        }

        return enabled.stream().filter(IndexedBranch::isDefault).findFirst();
    }

    private static boolean matchesBranch(
            IndexedBranch branch, MatchRequest request, ObjectMapper objectMapper) {
        if (!QueryMatcher.matches(branch.queryRules(), request.queryParams())) {
            return false;
        }
        if (!HeaderMatcher.matches(branch.headerRules(), request.headers())) {
            return false;
        }
        return matchesBody(branch, request.bodySnapshot(), objectMapper);
    }

    private static boolean matchesBody(
            IndexedBranch branch, BodySnapshot bodySnapshot, ObjectMapper objectMapper) {
        if (branch.bodyRule() == null) {
            return true;
        }
        return BodyMatcher.matches(
                branch.bodyRule(), bodySnapshot, objectMapper, branch.bodyRegexPattern());
    }
}

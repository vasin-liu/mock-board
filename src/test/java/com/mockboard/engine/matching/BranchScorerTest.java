package com.mockboard.engine.matching;

import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BranchScorerTest {

    private static final Comparator<IndexedBranch> ORDER = BranchScorer.BRANCH_ORDER;

    @Test
    void bodyRuleAdds100RegardlessOfQueryAndHeaderCounts() {
        var query = QueryMatcher.CompiledQueryRule.from(
                new MockConfig.QueryRule("a", QueryMatchType.EXACT, "1"));
        var header = HeaderMatcher.CompiledHeaderRule.from(
                new MockConfig.HeaderRule("X-Test", HeaderMatchType.PRESENT, null));
        var bodyRule = new MockConfig.BodyRule(BodyMatchType.JSON_EQUAL, "{}", null, null, null, null);

        IndexedBranch withBody = branch("b", 0, List.of(query), List.of(header), bodyRule);
        assertThat(BranchScorer.specificityScore(withBody)).isEqualTo(100 + 10 + 5);
    }

    @Test
    void queryOnlyLosesToQueryPlusHeaderWhenBothMatch() {
        var queryRule = QueryMatcher.CompiledQueryRule.from(
                new MockConfig.QueryRule("a", QueryMatchType.EXACT, "1"));
        var headerRule = HeaderMatcher.CompiledHeaderRule.from(
                new MockConfig.HeaderRule("X-Test", HeaderMatchType.PRESENT, null));

        IndexedBranch queryOnly = branch("a", 0, List.of(queryRule), List.of(), null);
        IndexedBranch queryAndHeader = branch("b", 1, List.of(queryRule), List.of(headerRule), null);

        assertThat(BranchScorer.specificityScore(queryOnly)).isEqualTo(5);
        assertThat(BranchScorer.specificityScore(queryAndHeader)).isEqualTo(15);
        assertThat(winner(queryOnly, queryAndHeader)).isEqualTo(queryAndHeader);
    }

    @Test
    void headerOnlyLosesToBodyJsonRuleWhenBothMatch() {
        var headerRule = HeaderMatcher.CompiledHeaderRule.from(
                new MockConfig.HeaderRule("X-Test", HeaderMatchType.PRESENT, null));
        var bodyRule = new MockConfig.BodyRule(BodyMatchType.JSON_EQUAL, "{}", null, null, null, null);

        IndexedBranch headerOnly = branch("a", 0, List.of(), List.of(headerRule), null);
        IndexedBranch bodyBranch = branch("b", 1, List.of(), List.of(), bodyRule);

        assertThat(BranchScorer.specificityScore(headerOnly)).isEqualTo(10);
        assertThat(BranchScorer.specificityScore(bodyBranch)).isEqualTo(100);
        assertThat(winner(headerOnly, bodyBranch)).isEqualTo(bodyBranch);
    }

    @Test
    void equalSpecificityLowerListIndexWins() {
        IndexedBranch index0 = branch("z", 0, List.of(), List.of(), null);
        IndexedBranch index1 = branch("a", 1, List.of(), List.of(), null);

        assertThat(winner(index0, index1)).isEqualTo(index0);
    }

    @Test
    void equalSpecificityAndIndexLowerBranchIdLexWins() {
        IndexedBranch laterId = branch("00000000-0000-0000-0000-00000000000b", 0, List.of(), List.of(), null);
        IndexedBranch earlierId = branch("00000000-0000-0000-0000-00000000000a", 0, List.of(), List.of(), null);

        assertThat(winner(laterId, earlierId)).isEqualTo(earlierId);
    }

    private static IndexedBranch winner(IndexedBranch left, IndexedBranch right) {
        return ORDER.compare(left, right) <= 0 ? left : right;
    }

    private static IndexedBranch branch(
            String branchId,
            int listIndex,
            List<QueryMatcher.CompiledQueryRule> queryRules,
            List<HeaderMatcher.CompiledHeaderRule> headerRules,
            MockConfig.BodyRule bodyRule) {
        return new IndexedBranch(
                branchId,
                listIndex,
                true,
                false,
                queryRules,
                headerRules,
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
    }
}

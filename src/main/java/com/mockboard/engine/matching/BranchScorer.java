package com.mockboard.engine.matching;

import java.util.Comparator;

/**
 * Deterministic branch winner ordering by condition specificity (D-14).
 */
public final class BranchScorer {

    private BranchScorer() {
    }

    public static int specificityScore(IndexedBranch branch) {
        int score = 0;
        if (branch.bodyRule() != null) {
            score += 100;
        }
        if (branch.headerRules() != null) {
            score += branch.headerRules().size() * 10;
        }
        if (branch.queryRules() != null) {
            score += branch.queryRules().size() * 5;
        }
        return score;
    }

    public static final Comparator<IndexedBranch> BRANCH_ORDER =
            Comparator.comparingInt(BranchScorer::specificityScore)
                    .reversed()
                    .thenComparingInt(IndexedBranch::listIndex)
                    .thenComparing(IndexedBranch::branchId);
}

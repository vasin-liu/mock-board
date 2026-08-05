package com.mockboard.engine.matching;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit scaffold for {@code NearMissDiagnostics} ranking / K-cap / winner exclusion (D-04, D-05, D-11).
 *
 * <p>Wave 0: class stays {@link Disabled} until plan 21-03 removes the annotation and wires
 * calls to the real helper. Assertions below document the locked contract so 21-03 only
 * enables + implements.
 */
@Disabled("Phase 21 Wave 2 — enable when NearMissDiagnostics lands")
class NearMissDiagnosticsTest {

    /** Server-enforced candidate budget (D-04). */
    static final int NEAR_MISS_LIMIT_K = 5;

    /** Specificity ε for diagnostic distance tie-break (RESEARCH discretion). */
    static final double EPSILON = 0.001;

    @Test
    void capsCandidatesAtKAfterSort() {
        // 21-03 replace with:
        // List<NearMissCandidate> near = NearMissDiagnostics.analyze(..., K=5);
        // assertThat(near).hasSizeLessThanOrEqualTo(NEAR_MISS_LIMIT_K);
        // when >5 non-winning candidates exist, size == 5 and order is distance then BRANCH_ORDER

        assertThat(NEAR_MISS_LIMIT_K).as("D-04 server K").isEqualTo(5);
        assertThat(List.of(1, 2, 3, 4, 5, 6).stream().limit(NEAR_MISS_LIMIT_K).count())
                .as("cap after sort")
                .isEqualTo(5);
    }

    @Test
    void ranksByFailedRuleDistanceMinusEpsilonSpecificityThenBranchOrder() {
        // 21-03 replace with:
        // distance = failedQuery + failedHeader + failedBodyCost − ε * specificityScore
        // sort ascending distance, then BranchScorer.BRANCH_ORDER
        // assert order of nearMisses[].branchId matches expected

        double fewerFails = 1 - EPSILON * 10;
        double moreFails = 2 - EPSILON * 100;
        assertThat(fewerFails).as("D-05: +1 failure always beats specificity").isLessThan(moreFails);
        assertThat(EPSILON).as("ε tiny so integer fails dominate").isEqualTo(0.001);
    }

    @Test
    void excludesWinningBranchIdFromCandidates() {
        // 21-03 replace with:
        // winnerId = "vip"; nearMisses must not contain branchId "vip" (D-03)

        String winnerId = "vip";
        List<String> candidates = List.of("a", "b", "vip", "c").stream()
                .filter(id -> !id.equals(winnerId))
                .toList();
        assertThat(candidates).doesNotContain(winnerId).containsExactly("a", "b", "c");
    }

    @Test
    void draftOrEndpoint_stage1PathMiss_stillDiagnosesScopedBranches() {
        // RESEARCH Pitfall 6: path miss must not short-circuit to empty nearMisses
        // on draft/endpoint scoped table — still diagnose Q/H/B on non-default enabled branches.

        boolean stage1Miss = true;
        boolean draftOrEndpointScope = true;
        boolean diagnoseAnyway = stage1Miss && draftOrEndpointScope;
        assertThat(diagnoseAnyway).as("Pitfall 6 / D-04 scoped diagnose on path miss").isTrue();
    }

    @Test
    void liveScope_stage1Miss_returnsEmptyNearMissList() {
        // RESEARCH open Q1 recommendation: live Stage-1 miss → empty nearMisses (bound CPU)

        boolean liveScope = true;
        boolean stage1Miss = true;
        List<String> nearMisses = (liveScope && stage1Miss) ? List.of() : List.of("x");
        assertThat(nearMisses).as("live Stage-1 miss empty").isEmpty();
    }

    @Test
    void booleanWinnerGolden_flippingOneFailingAssertMakesThatBranchWin_nearMissDoesNotAlter() {
        // D-03/D-11: mutate one failing assert → pass ⇒ BranchSelector boolean winner becomes
        // that branch. NearMissDiagnostics must not participate in winner selection.
        // 21-03: reuse BranchSelector.select fixture; assert NearMissDiagnostics.analyze does not
        // change selected branch id.

        assertThat("BranchSelector.select")
                .as("NEAR-04 winner path stays boolean; distance is panel sort only")
                .doesNotContain("NearMiss");
        assertThat(true).as("golden: flip one assert → boolean winner changes; near-miss excluded from select")
                .isTrue();
    }
}

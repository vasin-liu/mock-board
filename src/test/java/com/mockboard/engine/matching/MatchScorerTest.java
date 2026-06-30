package com.mockboard.engine.matching;

import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MatchScorerTest {

    private static final Comparator<IndexedEndpoint> GET_ORDER = MatchScorer.winnerOrder("GET");

    @Test
    void exactPathBeatsParamAtSamePriority() {
        IndexedEndpoint exact = route("GET", "/users/me", 5, 0, "b");
        IndexedEndpoint param = route("GET", "/users/{id}", 1, 20, "a");
        assertThat(winner(GET_ORDER, exact, param)).isEqualTo(exact);
    }

    @Test
    void singleWildcardBeatsParamForUsers42() {
        IndexedEndpoint star = route("GET", "/users/*", 1, 10, "a");
        IndexedEndpoint param = route("GET", "/users/{id}", 5, 20, "b");
        assertThat(winner(GET_ORDER, star, param)).isEqualTo(star);
    }

    @Test
    void singleSegmentWildcardBeatsDoubleStar() {
        IndexedEndpoint single = route("GET", "/a/*/c", 5, 30, "a");
        IndexedEndpoint dbl = route("GET", "/a/**", 5, 50, "b");
        assertThat(winner(GET_ORDER, single, dbl)).isEqualTo(single);
    }

    @Test
    void exactMethodBeatsAny() {
        IndexedEndpoint exactMethod = route("GET", "/x", 5, 0, "a");
        IndexedEndpoint anyMethod = route("ANY", "/x", 5, 0, "b");
        assertThat(winner(GET_ORDER, exactMethod, anyMethod)).isEqualTo(exactMethod);
    }

    @Test
    void uuidLexTieBreaksEqualScores() {
        IndexedEndpoint a = route("GET", "/tie", 3, 0, "00000000-0000-0000-0000-00000000000b");
        IndexedEndpoint b = route("GET", "/tie", 3, 0, "00000000-0000-0000-0000-00000000000a");
        assertThat(winner(GET_ORDER, a, b)).isEqualTo(b);
    }

    @Test
    void catchallAnyDoubleStarSortsAfterSpecificRoutes() {
        IndexedEndpoint specific = route("GET", "/users/me", 5, 0, "a");
        IndexedEndpoint catchall = route("ANY", "/**", 99, 50, "z");
        assertThat(winner(GET_ORDER, specific, catchall)).isEqualTo(specific);
    }

    private static IndexedEndpoint winner(
            Comparator<IndexedEndpoint> order, IndexedEndpoint left, IndexedEndpoint right) {
        return order.compare(left, right) <= 0 ? left : right;
    }

    private static IndexedEndpoint route(String method, String path, int priority, int pathScore, String sortId) {
        return new IndexedEndpoint(
                UUID.randomUUID(),
                1L,
                method,
                path,
                PathType.EXACT,
                null,
                pathScore,
                priority,
                sortId,
                List.of());
    }
}

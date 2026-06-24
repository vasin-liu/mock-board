package com.mockboard.engine.matching;

import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MatchScorerTest {

    private static final Comparator<IndexedRoute> GET_ORDER = MatchScorer.winnerOrder("GET");

    @Test
    void exactPathBeatsParamAtSamePriority() {
        IndexedRoute exact = route("GET", "/users/me", 5, 0, "b");
        IndexedRoute param = route("GET", "/users/{id}", 1, 20, "a");
        assertThat(winner(GET_ORDER, exact, param)).isEqualTo(exact);
    }

    @Test
    void singleWildcardBeatsParamForUsers42() {
        IndexedRoute star = route("GET", "/users/*", 1, 10, "a");
        IndexedRoute param = route("GET", "/users/{id}", 5, 20, "b");
        assertThat(winner(GET_ORDER, star, param)).isEqualTo(star);
    }

    @Test
    void singleSegmentWildcardBeatsDoubleStar() {
        IndexedRoute single = route("GET", "/a/*/c", 5, 30, "a");
        IndexedRoute dbl = route("GET", "/a/**", 5, 50, "b");
        assertThat(winner(GET_ORDER, single, dbl)).isEqualTo(single);
    }

    @Test
    void exactMethodBeatsAny() {
        IndexedRoute exactMethod = route("GET", "/x", 5, 0, "a");
        IndexedRoute anyMethod = route("ANY", "/x", 5, 0, "b");
        assertThat(winner(GET_ORDER, exactMethod, anyMethod)).isEqualTo(exactMethod);
    }

    @Test
    void uuidLexTieBreaksEqualScores() {
        IndexedRoute a = route("GET", "/tie", 3, 0, "00000000-0000-0000-0000-00000000000b");
        IndexedRoute b = route("GET", "/tie", 3, 0, "00000000-0000-0000-0000-00000000000a");
        assertThat(winner(GET_ORDER, a, b)).isEqualTo(b);
    }

    @Test
    void catchallAnyDoubleStarSortsAfterSpecificRoutes() {
        IndexedRoute specific = route("GET", "/users/me", 5, 0, "a");
        IndexedRoute catchall = route("ANY", "/**", 99, 50, "z");
        assertThat(winner(GET_ORDER, specific, catchall)).isEqualTo(specific);
    }

    private static IndexedRoute winner(Comparator<IndexedRoute> order, IndexedRoute left, IndexedRoute right) {
        return order.compare(left, right) <= 0 ? left : right;
    }

    private static IndexedRoute route(String method, String path, int priority, int pathScore, String sortId) {
        return new IndexedRoute(
                UUID.randomUUID(),
                method,
                path,
                PathType.EXACT,
                null,
                pathScore,
                priority,
                sortId,
                List.of(),
                List.of(),
                null,
                null,
                null,
                null);
    }
}

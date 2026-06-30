package com.mockboard.engine.matching;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PathMatcherTest {

    @Test
    void exactPathMatches() {
        assertThat(PathMatcher.matches(PathType.EXACT, null, "/users", "/users")).isTrue();
        assertThat(PathMatcher.matches(PathType.EXACT, null, "/users", "/users/1")).isFalse();
    }

    @Test
    void paramPathMatches() {
        String pattern = "/users/{id}";
        PathType type = PathPatternClassifier.classify(pattern);
        Object compiled = PathPatternClassifier.compile(pattern, type);

        assertThat(PathMatcher.matches(type, compiled, pattern, "/users/42")).isTrue();
        assertThat(PathMatcher.matches(type, compiled, pattern, "/users/42/posts")).isFalse();
    }

    @Test
    void singleWildcardMatchesOneSegment() {
        String pattern = "/api/*";
        PathType type = PathPatternClassifier.classify(pattern);
        Object compiled = PathPatternClassifier.compile(pattern, type);

        assertThat(PathMatcher.matches(type, compiled, pattern, "/api/foo")).isTrue();
        assertThat(PathMatcher.matches(type, compiled, pattern, "/api/foo/bar")).isFalse();
    }

    @Test
    void doubleWildcardMatchesMultipleSegments() {
        String pattern = "/api/**";
        PathType type = PathPatternClassifier.classify(pattern);
        Object compiled = PathPatternClassifier.compile(pattern, type);

        assertThat(PathMatcher.matches(type, compiled, pattern, "/api/foo/bar")).isTrue();
    }

    @Test
    void regexPathMatches() {
        String pattern = "/users/\\d+";
        PathType type = PathPatternClassifier.classify(pattern);
        Object compiled = PathPatternClassifier.compile(pattern, type);

        assertThat(PathMatcher.matches(type, compiled, pattern, "/users/42")).isTrue();
        assertThat(PathMatcher.matches(type, compiled, pattern, "/users/abc")).isFalse();
    }

    @Test
    void rootPathMatches() {
        assertThat(PathMatcher.matches(PathType.EXACT, null, "/", "/")).isTrue();
    }

    @Test
    void paramPathExtractsUrlParams() {
        String pattern = "/users/{id}";
        PathType type = PathPatternClassifier.classify(pattern);
        Object compiled = PathPatternClassifier.compile(pattern, type);

        assertThat(PathMatcher.extractUrlParams(type, compiled, "/users/alice"))
                .containsEntry("id", "alice");
    }

    @Test
    void regexPathReturnsEmptyUrlParams() {
        String pattern = "/users/\\d+";
        PathType type = PathPatternClassifier.classify(pattern);
        Object compiled = PathPatternClassifier.compile(pattern, type);

        assertThat(PathMatcher.extractUrlParams(type, compiled, "/users/42")).isEmpty();
    }

    @Test
    void pathMatchingIsCaseSensitive() {
        assertThat(PathMatcher.matches(PathType.EXACT, null, "/Users", "/users")).isFalse();
    }
}

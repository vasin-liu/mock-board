package com.mockboard.engine.matching;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PathPatternClassifierTest {

    @ParameterizedTest
    @CsvSource({
            "/users, EXACT",
            "/users/{id}, PARAM",
            "/api/**, WILDCARD",
            "/users/*, WILDCARD",
            "/users/\\d+, REGEX"
    })
    void classifiesPathTypes(String path, PathType expected) {
        assertThat(PathPatternClassifier.classify(path)).isEqualTo(expected);
    }

    @Test
    void validateRejectsUnclosedBrace() {
        assertThatThrownBy(() -> PathPatternClassifier.validate("/users/{unclosed"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unclosed");
    }

    @Test
    void validateRejectsInvalidRegex() {
        assertThatThrownBy(() -> PathPatternClassifier.validate("/users/[invalid"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid regex");
    }

    @Test
    void specificityOrderingMatchesResearchTable() {
        int exact = PathPatternClassifier.specificityScore("/users/me", PathType.EXACT);
        int wildcardStar = PathPatternClassifier.specificityScore("/users/*", PathType.WILDCARD);
        int param = PathPatternClassifier.specificityScore("/users/{id}", PathType.PARAM);
        int doubleStar = PathPatternClassifier.specificityScore("/api/**", PathType.WILDCARD);
        int regex = PathPatternClassifier.specificityScore("/users/\\d+", PathType.REGEX);

        assertThat(exact).isLessThan(wildcardStar);
        assertThat(wildcardStar).isLessThan(param);
        assertThat(param).isLessThan(doubleStar);
        assertThat(doubleStar).isLessThan(regex);
    }

    @Test
    void compileAndMatchParamPattern() {
        String pattern = "/users/{id}";
        PathType type = PathPatternClassifier.classify(pattern);
        Object compiled = PathPatternClassifier.compile(pattern, type);

        assertThat(PathPatternClassifier.matchesCompiled(compiled, "/users/42")).isTrue();
        assertThat(PathPatternClassifier.matchesCompiled(compiled, "/users")).isFalse();
    }

    @Test
    void compileAndMatchWildcardPattern() {
        String pattern = "/api/**";
        PathType type = PathPatternClassifier.classify(pattern);
        Object compiled = PathPatternClassifier.compile(pattern, type);

        assertThat(PathPatternClassifier.matchesCompiled(compiled, "/api/v1/items")).isTrue();
        assertThat(PathPatternClassifier.matchesCompiled(compiled, "/other")).isFalse();
    }

    @Test
    void compileAndMatchRegexPattern() {
        String pattern = "/users/\\d+";
        PathType type = PathPatternClassifier.classify(pattern);
        Object compiled = PathPatternClassifier.compile(pattern, type);

        assertThat(PathPatternClassifier.matchesCompiled(compiled, "/users/42")).isTrue();
        assertThat(PathPatternClassifier.matchesCompiled(compiled, "/users/abc")).isFalse();
    }
}

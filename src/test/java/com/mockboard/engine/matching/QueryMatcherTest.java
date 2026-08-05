package com.mockboard.engine.matching;

import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class QueryMatcherTest {

    @Test
    void emptyRulesReturnsTrue() {
        assertThat(QueryMatcher.matches(null, Map.of())).isTrue();
        assertThat(QueryMatcher.matches(List.of(), Map.of())).isTrue();
    }

    @Test
    void exactMatchWithSingleValue() {
        var rule = new MockConfig.QueryRule("status", QueryMatchType.EXACT, "active");
        var compiled = QueryMatcher.CompiledQueryRule.from(rule);

        assertThat(QueryMatcher.matches(List.of(compiled), Map.of("status", List.of("active")))).isTrue();
        assertThat(QueryMatcher.matches(List.of(compiled), Map.of("status", List.of("inactive")))).isFalse();
    }

    @Test
    void exactMatchWithMultiValueOr() {
        var rule = new MockConfig.QueryRule("tag", QueryMatchType.EXACT, "vip");
        var compiled = QueryMatcher.CompiledQueryRule.from(rule);

        assertThat(QueryMatcher.matches(List.of(compiled), Map.of("tag", List.of("guest", "vip")))).isTrue();
        assertThat(QueryMatcher.matches(List.of(compiled), Map.of("tag", List.of("guest", "member")))).isFalse();
    }

    @Test
    void regexMatch() {
        var rule = new MockConfig.QueryRule("page", QueryMatchType.REGEX, "\\d+");
        var compiled = QueryMatcher.CompiledQueryRule.from(rule);

        assertThat(QueryMatcher.matches(List.of(compiled), Map.of("page", List.of("42")))).isTrue();
        assertThat(QueryMatcher.matches(List.of(compiled), Map.of("page", List.of("abc")))).isFalse();
    }

    @Test
    void presentMatch() {
        var rule = new MockConfig.QueryRule("debug", QueryMatchType.PRESENT, null);
        var compiled = QueryMatcher.CompiledQueryRule.from(rule);

        assertThat(QueryMatcher.matches(List.of(compiled), Map.of("debug", List.of("1")))).isTrue();
        assertThat(QueryMatcher.matches(List.of(compiled), Map.of())).isFalse();
    }

    @Test
    void absentMatch() {
        var rule = new MockConfig.QueryRule("trace", QueryMatchType.ABSENT, null);
        var compiled = QueryMatcher.CompiledQueryRule.from(rule);

        assertThat(QueryMatcher.matches(List.of(compiled), Map.of())).isTrue();
        assertThat(QueryMatcher.matches(List.of(compiled), Map.of("trace", List.of("on")))).isFalse();
    }

    @Test
    void andLogicAcrossMultipleRules() {
        var statusRule = new MockConfig.QueryRule("status", QueryMatchType.EXACT, "active");
        var pageRule = new MockConfig.QueryRule("page", QueryMatchType.REGEX, "\\d+");
        var compiled = List.of(
                QueryMatcher.CompiledQueryRule.from(statusRule),
                QueryMatcher.CompiledQueryRule.from(pageRule));

        assertThat(QueryMatcher.matches(
                        compiled, Map.of("status", List.of("active"), "page", List.of("2"))))
                .isTrue();
        assertThat(QueryMatcher.matches(
                        compiled, Map.of("status", List.of("active"), "page", List.of("x"))))
                .isFalse();
    }

    @Test
    void exactWithNullRuleValue_doesNotThrow_andDoesNotMatch() {
        var rule = new MockConfig.QueryRule("tier", QueryMatchType.EXACT, null);
        var compiled = QueryMatcher.CompiledQueryRule.from(rule);

        assertThat(QueryMatcher.matches(List.of(compiled), Map.of("tier", List.of("pro")))).isFalse();
    }

    // --- Phase 21 Wave 0 — failedRules parity (D-06); enable in 21-01 ---

    @Test
    @Disabled("Phase 21 Wave 1 — enable when QueryMatcher.failedRules lands (21-01)")
    void failedRules_parityWithMatches_listsOnlyFailingCompiledRules() {
        // 21-01: failedRules reuses matchesRule; matches() false ⇔ failedRules non-empty for
        // that rule set; order stable; empty rules → empty list (D-06).
        assertThat("failedRules").as("D-06 QueryMatcher.failedRules parity stub").isNotBlank();
    }
}

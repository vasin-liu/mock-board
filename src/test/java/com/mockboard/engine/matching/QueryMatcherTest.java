package com.mockboard.engine.matching;

import com.mockboard.domain.MockConfig;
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

    // --- Phase 21 Wave 1 — failedRules parity (D-06) ---

    @Test
    void failedRules_emptyOrNullRules_returnsEmptyList_andMatchesStillTrue() {
        assertThat(QueryMatcher.failedRules(null, Map.of())).isEmpty();
        assertThat(QueryMatcher.failedRules(List.of(), Map.of())).isEmpty();
        assertThat(QueryMatcher.matches(null, Map.of())).isTrue();
        assertThat(QueryMatcher.matches(List.of(), Map.of())).isTrue();
    }

    @Test
    void failedRules_parityWithMatches_listsOnlyFailingCompiledRules() {
        var status = QueryMatcher.CompiledQueryRule.from(
                new MockConfig.QueryRule("status", QueryMatchType.EXACT, "active"));
        var page = QueryMatcher.CompiledQueryRule.from(
                new MockConfig.QueryRule("page", QueryMatchType.REGEX, "\\d+"));
        var debug = QueryMatcher.CompiledQueryRule.from(
                new MockConfig.QueryRule("debug", QueryMatchType.PRESENT, null));
        var rules = List.of(status, page, debug);

        // All pass → empty failedRules; matches true
        Map<String, List<String>> allPass =
                Map.of("status", List.of("active"), "page", List.of("2"), "debug", List.of("1"));
        assertThat(QueryMatcher.matches(rules, allPass)).isTrue();
        assertThat(QueryMatcher.failedRules(rules, allPass)).isEmpty();

        // status + page fail; debug passes → only two summaries, stable order
        Map<String, List<String>> twoFail =
                Map.of("status", List.of("inactive"), "page", List.of("x"), "debug", List.of("1"));
        assertThat(QueryMatcher.matches(rules, twoFail)).isFalse();
        List<String> failed = QueryMatcher.failedRules(rules, twoFail);
        assertThat(failed).hasSize(2);
        assertThat(failed.get(0)).isEqualTo("query status exact active");
        assertThat(failed.get(1)).isEqualTo("query page regex \\d+");
        assertThat(failed).doesNotContain("query debug present ");

        // Parity: matches false ⇔ failedRules non-empty when rules non-empty
        assertThat(QueryMatcher.matches(rules, twoFail)).isEqualTo(failed.isEmpty() ? true : false);
        assertThat(failed).isNotEmpty();
    }

    @Test
    void failedRules_returnsImmutableList() {
        var rule = QueryMatcher.CompiledQueryRule.from(
                new MockConfig.QueryRule("tier", QueryMatchType.EXACT, "pro"));
        List<String> failed = QueryMatcher.failedRules(List.of(rule), Map.of());
        assertThat(failed).containsExactly("query tier exact pro");
        org.junit.jupiter.api.Assertions.assertThrows(
                UnsupportedOperationException.class, () -> failed.add("x"));
    }
}

package com.mockboard.engine.matching;

import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class HeaderMatcherTest {

    @Test
    void emptyRulesReturnsTrue() {
        assertThat(HeaderMatcher.matches(null, Map.of())).isTrue();
        assertThat(HeaderMatcher.matches(List.of(), Map.of())).isTrue();
    }

    @Test
    void headerNameLookupIsCaseInsensitive() {
        var rule = new MockConfig.HeaderRule("Content-Type", HeaderMatchType.EXACT, "application/json");
        var compiled = HeaderMatcher.CompiledHeaderRule.from(rule);

        assertThat(HeaderMatcher.matches(List.of(compiled), Map.of("content-type", "application/json")))
                .isTrue();
    }

    @Test
    void exactMatch() {
        var rule = new MockConfig.HeaderRule("X-Api-Key", HeaderMatchType.EXACT, "secret");
        var compiled = HeaderMatcher.CompiledHeaderRule.from(rule);

        assertThat(HeaderMatcher.matches(List.of(compiled), Map.of("x-api-key", "secret"))).isTrue();
        assertThat(HeaderMatcher.matches(List.of(compiled), Map.of("x-api-key", "other"))).isFalse();
    }

    @Test
    void regexMatch() {
        var rule = new MockConfig.HeaderRule("X-Version", HeaderMatchType.REGEX, "v\\d+");
        var compiled = HeaderMatcher.CompiledHeaderRule.from(rule);

        assertThat(HeaderMatcher.matches(List.of(compiled), Map.of("x-version", "v2"))).isTrue();
        assertThat(HeaderMatcher.matches(List.of(compiled), Map.of("x-version", "beta"))).isFalse();
    }

    @Test
    void presentMatch() {
        var rule = new MockConfig.HeaderRule("Authorization", HeaderMatchType.PRESENT, null);
        var compiled = HeaderMatcher.CompiledHeaderRule.from(rule);

        assertThat(HeaderMatcher.matches(List.of(compiled), Map.of("authorization", "Bearer x"))).isTrue();
        assertThat(HeaderMatcher.matches(List.of(compiled), Map.of())).isFalse();
    }

    @Test
    void absentMatch() {
        var rule = new MockConfig.HeaderRule("X-Debug", HeaderMatchType.ABSENT, null);
        var compiled = HeaderMatcher.CompiledHeaderRule.from(rule);

        assertThat(HeaderMatcher.matches(List.of(compiled), Map.of())).isTrue();
        assertThat(HeaderMatcher.matches(List.of(compiled), Map.of("x-debug", "1"))).isFalse();
    }

    @Test
    void andLogicAcrossMultipleRules() {
        var typeRule = new MockConfig.HeaderRule("Content-Type", HeaderMatchType.EXACT, "application/json");
        var authRule = new MockConfig.HeaderRule("Authorization", HeaderMatchType.PRESENT, null);
        var compiled = List.of(
                HeaderMatcher.CompiledHeaderRule.from(typeRule),
                HeaderMatcher.CompiledHeaderRule.from(authRule));

        assertThat(HeaderMatcher.matches(
                        compiled,
                        Map.of("content-type", "application/json", "authorization", "Bearer token")))
                .isTrue();
        assertThat(HeaderMatcher.matches(
                        compiled, Map.of("content-type", "application/json")))
                .isFalse();
    }

    @Test
    void exactWithNullRuleValue_doesNotThrow_andDoesNotMatch() {
        var rule = new MockConfig.HeaderRule("test", HeaderMatchType.EXACT, null);
        var compiled = HeaderMatcher.CompiledHeaderRule.from(rule);

        assertThat(HeaderMatcher.matches(List.of(compiled), Map.of("test", "123"))).isFalse();
        assertThat(HeaderMatcher.matches(List.of(compiled), Map.of())).isFalse();
    }

    // --- Phase 21 Wave 1 — failedRules parity (D-06) ---

    @Test
    void failedRules_emptyOrNullRules_returnsEmptyList() {
        assertThat(HeaderMatcher.failedRules(null, Map.of())).isEmpty();
        assertThat(HeaderMatcher.failedRules(List.of(), Map.of())).isEmpty();
        assertThat(HeaderMatcher.matches(null, Map.of())).isTrue();
        assertThat(HeaderMatcher.matches(List.of(), Map.of())).isTrue();
    }

    @Test
    void failedRules_parityWithMatches_listsOnlyFailingCompiledRules() {
        var type = HeaderMatcher.CompiledHeaderRule.from(
                new MockConfig.HeaderRule("Content-Type", HeaderMatchType.EXACT, "application/json"));
        var auth = HeaderMatcher.CompiledHeaderRule.from(
                new MockConfig.HeaderRule("Authorization", HeaderMatchType.PRESENT, null));
        var version = HeaderMatcher.CompiledHeaderRule.from(
                new MockConfig.HeaderRule("X-Version", HeaderMatchType.REGEX, "v\\d+"));
        var rules = List.of(type, auth, version);

        // All pass (case-insensitive header names) → empty failedRules
        Map<String, String> allPass = Map.of(
                "content-type", "application/json",
                "authorization", "Bearer x",
                "x-version", "v2");
        assertThat(HeaderMatcher.matches(rules, allPass)).isTrue();
        assertThat(HeaderMatcher.failedRules(rules, allPass)).isEmpty();

        // type + version fail; auth passes → two summaries, stable order
        Map<String, String> twoFail = Map.of(
                "content-type", "text/plain",
                "authorization", "Bearer x",
                "x-version", "beta");
        assertThat(HeaderMatcher.matches(rules, twoFail)).isFalse();
        List<String> failed = HeaderMatcher.failedRules(rules, twoFail);
        assertThat(failed).hasSize(2);
        assertThat(failed.get(0)).isEqualTo("header Content-Type exact application/json");
        assertThat(failed.get(1)).isEqualTo("header X-Version regex v\\d+");
        assertThat(failed).doesNotContain("header Authorization present ");

        // Parity: matches false ⇔ failedRules non-empty when rules non-empty
        assertThat(failed).isNotEmpty();
        assertThat(HeaderMatcher.matches(rules, twoFail)).isFalse();
    }

    @Test
    void failedRules_returnsImmutableList() {
        var rule = HeaderMatcher.CompiledHeaderRule.from(
                new MockConfig.HeaderRule("X-Api-Key", HeaderMatchType.EXACT, "secret"));
        List<String> failed = HeaderMatcher.failedRules(List.of(rule), Map.of());
        assertThat(failed).containsExactly("header X-Api-Key exact secret");
        org.junit.jupiter.api.Assertions.assertThrows(
                UnsupportedOperationException.class, () -> failed.add("x"));
    }
}

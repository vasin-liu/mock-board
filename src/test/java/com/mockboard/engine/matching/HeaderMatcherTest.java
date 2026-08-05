package com.mockboard.engine.matching;

import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.Disabled;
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

    // --- Phase 21 Wave 0 — failedRules parity (D-06); enable in 21-01 ---

    @Test
    @Disabled("Phase 21 Wave 1 — enable when HeaderMatcher.failedRules lands (21-01)")
    void failedRules_parityWithMatches_listsOnlyFailingCompiledRules() {
        // 21-01: failedRules reuses matchesRule; case-insensitive header names preserved;
        // matches() false ⇔ failedRules non-empty (D-06).
        assertThat("failedRules").as("D-06 HeaderMatcher.failedRules parity stub").isNotBlank();
    }
}

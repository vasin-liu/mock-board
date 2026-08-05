package com.mockboard.engine.matching;

import com.mockboard.domain.MockConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Query-parameter dimension matcher (D-18/D-19/D-23).
 */
public final class QueryMatcher {

    private QueryMatcher() {
    }

    /**
     * Rule with optional pre-compiled regex (built at {@code rebuild()} time).
     */
    public record CompiledQueryRule(MockConfig.QueryRule rule, Pattern regexPattern) {

        public static CompiledQueryRule from(MockConfig.QueryRule rule) {
            Pattern pattern = null;
            if (rule.type() == QueryMatchType.REGEX && rule.value() != null) {
                pattern = Pattern.compile(rule.value());
            }
            return new CompiledQueryRule(rule, pattern);
        }
    }

    public static boolean matches(List<CompiledQueryRule> rules, Map<String, List<String>> queryParams) {
        if (rules == null || rules.isEmpty()) {
            return true;
        }
        Map<String, List<String>> params = queryParams != null ? queryParams : Map.of();
        for (CompiledQueryRule compiled : rules) {
            if (!matchesRule(compiled, params)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns human-readable summaries for each compiled query rule that fails
     * {@link #matchesRule} (D-06). Shares the same eval path as {@link #matches}.
     * Tone aligns with AttributionBuilder query lines: {@code query name type value}.
     */
    public static List<String> failedRules(
            List<CompiledQueryRule> rules, Map<String, List<String>> queryParams) {
        if (rules == null || rules.isEmpty()) {
            return List.of();
        }
        Map<String, List<String>> params = queryParams != null ? queryParams : Map.of();
        List<String> failed = new ArrayList<>();
        for (CompiledQueryRule compiled : rules) {
            if (!matchesRule(compiled, params)) {
                failed.add(summarizeRule(compiled.rule()));
            }
        }
        return List.copyOf(failed);
    }

    private static String summarizeRule(MockConfig.QueryRule rule) {
        String type =
                rule.type() != null ? rule.type().name().toLowerCase(Locale.ROOT) : "";
        return String.format(
                Locale.ROOT,
                "query %s %s %s",
                rule.name(),
                type,
                rule.value() != null ? rule.value() : "");
    }

    private static boolean matchesRule(CompiledQueryRule compiled, Map<String, List<String>> queryParams) {
        MockConfig.QueryRule rule = compiled.rule();
        if (rule.type() == null) {
            return false;
        }
        List<String> values = queryParams.get(rule.name());

        return switch (rule.type()) {
            case PRESENT -> hasPresentValue(values);
            case ABSENT -> !hasPresentValue(values);
            // Null rule value is incomplete config — no match, never NPE (try-match draft path)
            case EXACT ->
                    rule.value() != null
                            && values != null
                            && values.stream().anyMatch(v -> rule.value().equals(v));
            case REGEX -> {
                Pattern pattern = compiled.regexPattern();
                if (pattern == null || values == null) {
                    yield false;
                }
                yield values.stream().anyMatch(v -> v != null && pattern.matcher(v).matches());
            }
        };
    }

    private static boolean hasPresentValue(List<String> values) {
        return values != null && values.stream().anyMatch(v -> v != null);
    }
}

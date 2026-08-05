package com.mockboard.engine.matching;

import com.mockboard.domain.MockConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Header dimension matcher (D-18/D-19 case-insensitive header names).
 */
public final class HeaderMatcher {

    private HeaderMatcher() {
    }

    /**
     * Rule with optional pre-compiled regex (built at {@code rebuild()} time).
     */
    public record CompiledHeaderRule(MockConfig.HeaderRule rule, Pattern regexPattern) {

        public static CompiledHeaderRule from(MockConfig.HeaderRule rule) {
            Pattern pattern = null;
            if (rule.type() == HeaderMatchType.REGEX && rule.value() != null) {
                pattern = Pattern.compile(rule.value());
            }
            return new CompiledHeaderRule(rule, pattern);
        }
    }

    public static boolean matches(List<CompiledHeaderRule> rules, Map<String, String> headers) {
        if (rules == null || rules.isEmpty()) {
            return true;
        }
        Map<String, String> normalized = normalizeHeaderNames(headers);
        for (CompiledHeaderRule compiled : rules) {
            if (!matchesRule(compiled, normalized)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns human-readable summaries for each compiled header rule that fails
     * {@link #matchesRule} (D-06). Shares the same eval path as {@link #matches}
     * (including case-insensitive header names). Tone aligns with AttributionBuilder
     * header lines: {@code header name type value}.
     */
    public static List<String> failedRules(List<CompiledHeaderRule> rules, Map<String, String> headers) {
        if (rules == null || rules.isEmpty()) {
            return List.of();
        }
        Map<String, String> normalized = normalizeHeaderNames(headers);
        List<String> failed = new ArrayList<>();
        for (CompiledHeaderRule compiled : rules) {
            if (!matchesRule(compiled, normalized)) {
                failed.add(summarizeRule(compiled.rule()));
            }
        }
        return List.copyOf(failed);
    }

    private static String summarizeRule(MockConfig.HeaderRule rule) {
        String type =
                rule.type() != null ? rule.type().name().toLowerCase(Locale.ROOT) : "";
        return String.format(
                Locale.ROOT,
                "header %s %s %s",
                rule.name(),
                type,
                rule.value() != null ? rule.value() : "");
    }

    private static Map<String, String> normalizeHeaderNames(Map<String, String> headers) {
        if (headers == null || headers.isEmpty()) {
            return Map.of();
        }
        Map<String, String> normalized = new java.util.HashMap<>();
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null) {
                normalized.put(entry.getKey().toLowerCase(Locale.ROOT), entry.getValue());
            }
        }
        return normalized;
    }

    private static boolean matchesRule(CompiledHeaderRule compiled, Map<String, String> headers) {
        MockConfig.HeaderRule rule = compiled.rule();
        if (rule.type() == null) {
            return false;
        }
        String ruleName = rule.name() != null ? rule.name().toLowerCase(Locale.ROOT) : null;
        String value = ruleName != null ? headers.get(ruleName) : null;

        return switch (rule.type()) {
            case PRESENT -> value != null;
            case ABSENT -> value == null;
            // Null rule value is incomplete config — no match, never NPE (try-match draft path)
            case EXACT -> rule.value() != null && rule.value().equals(value);
            case REGEX -> {
                Pattern pattern = compiled.regexPattern();
                if (pattern == null || value == null) {
                    yield false;
                }
                yield pattern.matcher(value).matches();
            }
        };
    }
}

package com.mockboard.logging;

import com.mockboard.domain.RequestLog;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.IndexedEndpoint;
import com.mockboard.engine.matching.MatchContext;
import com.mockboard.engine.matching.MatchRequest;
import com.mockboard.engine.matching.MatchScorer;
import com.mockboard.engine.matching.PathType;
import com.mockboard.engine.matching.QueryMatcher;
import com.mockboard.engine.matching.HeaderMatcher;
import com.mockboard.domain.MockConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Server-side match attribution assembly at dispatch time (LOG-02, D-07–D-11, D-14).
 */
public final class AttributionBuilder {

    private AttributionBuilder() {}

    public static boolean isCatchall(IndexedEndpoint endpoint) {
        return "ANY".equalsIgnoreCase(endpoint.method()) && "/**".equals(endpoint.path());
    }

    public static AttributionPayload build(MatchContext context, MatchRequest request) {
        IndexedEndpoint endpoint = context.endpoint();
        var branch = context.branch();

        int methodScore = MatchScorer.methodScore(endpoint.method(), request.method());
        String scoringNarrative =
                String.format(
                        Locale.ROOT,
                        "在候选接口中按方法特异性(%d)、路径特异性(%d)、优先级(%d)选中",
                        methodScore,
                        endpoint.pathSpecificityScore(),
                        endpoint.priority());

        List<String> querySummaries = summarizeQueryRules(branch.queryRules());
        List<String> headerSummaries = summarizeHeaderRules(branch.headerRules());
        String bodySummary = summarizeBodyRule(branch.bodyRule());

        String explanation = null;
        if (branch.isDefault()) {
            explanation = "所有非默认分支不匹配，走默认分支兜底";
        } else if (isCatchall(endpoint)) {
            explanation = "通配 catchall 接口 ANY /** 命中";
        }

        return new AttributionPayload(
                explanation,
                scoringNarrative,
                pathTypeLabel(endpoint.pathType()),
                querySummaries,
                headerSummaries,
                bodySummary,
                branch.isDefault(),
                endpoint.endpointVersion());
    }

    public static AttributionPayload buildStatic(LogOutcome outcome, String method, String normalizedPath) {
        String explanation =
                switch (outcome) {
                    case NO_MATCH ->
                            String.format(
                                    Locale.ROOT,
                                    "无接口匹配 %s %s",
                                    method.toUpperCase(Locale.ROOT),
                                    normalizedPath);
                    case GLOBAL_FALLBACK ->
                            String.format(
                                    Locale.ROOT,
                                    "无接口匹配 %s %s，走全局兜底响应",
                                    method.toUpperCase(Locale.ROOT),
                                    normalizedPath);
                    case DELAY_SATURATED -> "延迟池饱和，无法调度异步延迟响应";
                    case CATCHALL -> "通配 catchall 接口 ANY /** 命中";
                    case MATCHED -> null;
                };
        return new AttributionPayload(
                explanation, null, null, List.of(), List.of(), null, false, null);
    }

    public static String summarize(AttributionPayload payload) {
        if (payload == null) {
            return "";
        }
        if (payload.explanation() != null && !payload.explanation().isBlank()) {
            return truncate(payload.explanation(), 80);
        }
        if (payload.defaultBranch()) {
            return truncate("默认分支兜底", 80);
        }
        if (payload.scoringNarrative() != null && !payload.scoringNarrative().isBlank()) {
            return truncate(payload.scoringNarrative(), 80);
        }
        return "";
    }

    /**
     * Prefix call-log summary with extended-fault kind (Phase 10 Pattern 7).
     * Saturation / no-fault paths leave {@code baseSummary} unchanged.
     */
    public static String summarizeWithExtendedFault(
            AttributionPayload payload,
            MockConfig.FaultMode faultMode,
            MockConfig.TimeoutStyle timeoutStyle,
            MockConfig.MalformedPreset malformedPreset) {
        String base = summarize(payload);
        String prefix = extendedFaultPrefix(faultMode, timeoutStyle, malformedPreset);
        if (prefix == null) {
            return base;
        }
        if (base == null || base.isBlank()) {
            return truncate(prefix, 80);
        }
        return truncate(prefix + " | " + base, 80);
    }

    /** @return e.g. {@code 扩展故障:timeout/gateway}, or null when no extended fault */
    public static String extendedFaultPrefix(
            MockConfig.FaultMode faultMode,
            MockConfig.TimeoutStyle timeoutStyle,
            MockConfig.MalformedPreset malformedPreset) {
        if (faultMode == null) {
            return null;
        }
        return switch (faultMode) {
            case TIMEOUT -> {
                String style =
                        timeoutStyle == MockConfig.TimeoutStyle.CLOSE ? "close" : "gateway";
                yield "扩展故障:timeout/" + style;
            }
            case CONNECTION_RESET -> "扩展故障:connection_reset";
            case MALFORMED ->
                    "扩展故障:malformed:"
                            + (malformedPreset != null
                                    ? malformedPresetLabel(malformedPreset)
                                    : "unknown");
        };
    }

    private static String malformedPresetLabel(MockConfig.MalformedPreset preset) {
        return switch (preset) {
            case TRUNCATED_BODY -> "truncated_body";
            case WRONG_CONTENT_LENGTH -> "wrong_content_length";
            case INVALID_JSON -> "invalid_json";
        };
    }

    private static List<String> summarizeQueryRules(List<QueryMatcher.CompiledQueryRule> rules) {
        if (rules == null || rules.isEmpty()) {
            return List.of();
        }
        List<String> summaries = new ArrayList<>();
        for (QueryMatcher.CompiledQueryRule compiled : rules) {
            MockConfig.QueryRule rule = compiled.rule();
            summaries.add(
                    String.format(
                            Locale.ROOT,
                            "query %s %s %s",
                            rule.name(),
                            rule.type().name().toLowerCase(Locale.ROOT),
                            rule.value() != null ? rule.value() : ""));
        }
        return summaries;
    }

    private static List<String> summarizeHeaderRules(List<HeaderMatcher.CompiledHeaderRule> rules) {
        if (rules == null || rules.isEmpty()) {
            return List.of();
        }
        List<String> summaries = new ArrayList<>();
        for (HeaderMatcher.CompiledHeaderRule compiled : rules) {
            MockConfig.HeaderRule rule = compiled.rule();
            summaries.add(
                    String.format(
                            Locale.ROOT,
                            "header %s %s %s",
                            rule.name(),
                            rule.type().name().toLowerCase(Locale.ROOT),
                            rule.value() != null ? rule.value() : ""));
        }
        return summaries;
    }

    private static String summarizeBodyRule(MockConfig.BodyRule bodyRule) {
        if (bodyRule == null) {
            return null;
        }
        if (bodyRule.type() == BodyMatchType.JSON_ASSERT) {
            List<List<MockConfig.BodyAssert>> groups = bodyRule.assertGroups();
            if (groups != null && !groups.isEmpty()) {
                String groupParts =
                        groups.stream()
                                .map(AttributionBuilder::summarizeAssertGroup)
                                .collect(Collectors.joining(" || "));
                return "body json_assert " + groupParts;
            }
            List<MockConfig.BodyAssert> asserts = bodyRule.asserts();
            if (asserts == null || asserts.isEmpty()) {
                return "body json_assert";
            }
            String parts =
                    asserts.stream()
                            .map(a -> a.path() + " " + a.op().name())
                            .collect(Collectors.joining(" && "));
            return "body json_assert " + parts;
        }
        if (bodyRule.type() == BodyMatchType.MULTIPART_FIELDS) {
            List<MockConfig.MultipartFieldRule> fields = bodyRule.multipartFields();
            if (fields == null || fields.isEmpty()) {
                return "body multipart";
            }
            String parts =
                    fields.stream()
                            .map(f -> f.name() + " " + f.op().name())
                            .collect(Collectors.joining(" && "));
            return "body multipart " + parts;
        }
        return String.format(
                Locale.ROOT,
                "body %s %s",
                bodyRule.type().name().toLowerCase(Locale.ROOT),
                bodyRule.value());
    }

    private static String summarizeAssertGroup(List<MockConfig.BodyAssert> group) {
        if (group == null || group.isEmpty()) {
            return "";
        }
        return group.stream()
                .map(a -> a.path() + " " + a.op().name())
                .collect(Collectors.joining(" && "));
    }

    private static String pathTypeLabel(PathType pathType) {
        return switch (pathType) {
            case EXACT -> "精确";
            case PARAM -> "路径参数";
            case WILDCARD -> "通配";
            case REGEX -> "正则";
        };
    }

    private static String truncate(String value, int maxLen) {
        if (value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen - 1) + "…";
    }
}

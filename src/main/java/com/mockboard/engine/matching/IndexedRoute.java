package com.mockboard.engine.matching;

import com.mockboard.domain.MockConfig;

import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Route entry with compiled matchers and precomputed path specificity (D-34).
 */
public record IndexedRoute(
        UUID endpointId,
        String method,
        String path,
        PathType pathType,
        Object compiledPathMatcher,
        int pathSpecificityScore,
        int priority,
        String sortId,
        List<QueryMatcher.CompiledQueryRule> queryRules,
        List<HeaderMatcher.CompiledHeaderRule> headerRules,
        MockConfig.BodyRule bodyRule,
        Pattern bodyRegexPattern,
        String responseBody,
        String responseContentType) {}

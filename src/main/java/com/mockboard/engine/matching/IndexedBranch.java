package com.mockboard.engine.matching;

import com.mockboard.domain.MockConfig;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Branch snapshot with compiled matchers and response payload (D-14/D-15).
 */
public record IndexedBranch(
        String branchId,
        int listIndex,
        boolean enabled,
        boolean isDefault,
        List<QueryMatcher.CompiledQueryRule> queryRules,
        List<HeaderMatcher.CompiledHeaderRule> headerRules,
        MockConfig.BodyRule bodyRule,
        Pattern bodyRegexPattern,
        int statusCode,
        String contentType,
        List<MockConfig.ResponseHeader> headers,
        MockConfig.BodyMode bodyMode,
        String body,
        Integer delayMs,
        MockConfig.FaultMode faultMode,
        MockConfig.TimeoutStyle timeoutStyle,
        MockConfig.MalformedPreset malformedPreset) {}

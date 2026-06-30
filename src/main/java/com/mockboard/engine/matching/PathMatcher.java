package com.mockboard.engine.matching;

import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Path-dimension matcher for indexed routes (D-06 case-sensitive).
 */
public final class PathMatcher {

    private PathMatcher() {
    }

    public static boolean matches(
            PathType type,
            Object compiledMatcher,
            String storedPath,
            String normalizedRequestPath) {
        return switch (type) {
            case EXACT -> storedPath.equals(normalizedRequestPath);
            case PARAM, WILDCARD -> {
                PathPattern pathPattern = (PathPattern) compiledMatcher;
                yield pathPattern.matches(PathContainer.parsePath(normalizedRequestPath));
            }
            case REGEX -> {
                Pattern pattern = (Pattern) compiledMatcher;
                yield pattern.matcher(normalizedRequestPath).matches();
            }
        };
    }

    /**
     * Extracts named path captures for PARAM routes via Spring {@link PathPattern#matchAndExtract} (D-11).
     * REGEX/WILDCARD/EXACT return an empty map (D-12).
     */
    public static Map<String, String> extractUrlParams(
            PathType type, Object compiledMatcher, String normalizedRequestPath) {
        if (type != PathType.PARAM || !(compiledMatcher instanceof PathPattern pathPattern)) {
            return Map.of();
        }
        PathPattern.PathMatchInfo info =
                pathPattern.matchAndExtract(PathContainer.parsePath(normalizedRequestPath));
        if (info == null) {
            return Map.of();
        }
        Map<String, String> decoded = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : info.getUriVariables().entrySet()) {
            String value = entry.getValue();
            if (value == null) {
                decoded.put(entry.getKey(), "");
            } else {
                decoded.put(entry.getKey(), URLDecoder.decode(value, StandardCharsets.UTF_8));
            }
        }
        return Collections.unmodifiableMap(decoded);
    }
}

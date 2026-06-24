package com.mockboard.engine.matching;

import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;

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
}

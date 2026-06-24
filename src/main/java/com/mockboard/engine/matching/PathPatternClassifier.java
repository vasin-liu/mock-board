package com.mockboard.engine.matching;

import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Classifies, validates, compiles, and scores WireMock-style path patterns (D-01/D-02/D-04).
 */
public final class PathPatternClassifier {

    private static final int MAX_REGEX_LENGTH = 512;
    private static final int REGEX_BASE_SCORE = 1000;
    private static final int LENGTH_BONUS_CAP = 200;

    private static final PathPatternParser PATH_PATTERN_PARSER = new PathPatternParser();

    static {
        PATH_PATTERN_PARSER.setCaseSensitive(true);
    }

    private PathPatternClassifier() {
    }

    public static PathType classify(String normalizedPath) {
        if (isRegexPattern(normalizedPath)) {
            return PathType.REGEX;
        }
        if (normalizedPath.contains("**") || normalizedPath.contains("*")) {
            return PathType.WILDCARD;
        }
        if (hasPathParams(normalizedPath)) {
            return PathType.PARAM;
        }
        return PathType.EXACT;
    }

    public static void validate(String normalizedPath) {
        if (normalizedPath == null || normalizedPath.isBlank()) {
            throw new IllegalArgumentException("Path must not be blank");
        }
        if (hasUnclosedBrace(normalizedPath)) {
            throw new IllegalArgumentException("Invalid path pattern: unclosed '{'");
        }

        PathType type = classify(normalizedPath);
        if (type == PathType.REGEX) {
            if (normalizedPath.length() > MAX_REGEX_LENGTH) {
                throw new IllegalArgumentException(
                        "Regex path pattern exceeds maximum length of " + MAX_REGEX_LENGTH);
            }
            try {
                Pattern.compile("^" + normalizedPath + "$");
            } catch (PatternSyntaxException ex) {
                throw new IllegalArgumentException("Invalid regex path pattern: " + ex.getDescription());
            }
            return;
        }

        try {
            PATH_PATTERN_PARSER.parse(normalizedPath);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid path pattern: " + ex.getMessage());
        }
    }

    public static Object compile(String normalizedPath, PathType type) {
        return switch (type) {
            case EXACT -> null;
            case PARAM, WILDCARD -> PATH_PATTERN_PARSER.parse(normalizedPath);
            case REGEX -> Pattern.compile("^" + normalizedPath + "$");
        };
    }

    public static int specificityScore(String normalizedPath, PathType type) {
        if (type == PathType.REGEX) {
            return REGEX_BASE_SCORE + normalizedPath.length();
        }

        int segmentScore = 0;
        for (String segment : normalizedPath.split("/")) {
            if (segment.isEmpty()) {
                continue;
            }
            segmentScore += segmentWeight(segment);
        }
        return segmentScore + Math.max(0, LENGTH_BONUS_CAP - normalizedPath.length());
    }

    private static int segmentWeight(String segment) {
        if ("**".equals(segment)) {
            return 50;
        }
        if ("*".equals(segment)) {
            return 10;
        }
        if (segment.startsWith("{") && segment.endsWith("}")) {
            return 20;
        }
        return 0;
    }

    private static boolean isRegexPattern(String path) {
        String stripped = path.replaceAll("\\{[a-zA-Z0-9_]+}", "");
        stripped = stripped.replace("**", "");
        stripped = stripped.replace("*", "");
        return stripped.matches(".*(\\\\[dwsDWS]|\\\\.|\\[|\\(|\\+|\\?|\\||\\^|\\$).*");
    }

    private static boolean hasPathParams(String path) {
        return path.matches(".*\\{[a-zA-Z0-9_]+}.*");
    }

    private static boolean hasUnclosedBrace(String path) {
        int depth = 0;
        for (int i = 0; i < path.length(); i++) {
            char c = path.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth < 0) {
                    return true;
                }
            }
        }
        return depth != 0;
    }

    /**
     * Convenience for tests: match a compiled pattern against a normalized request path.
     */
    static boolean matchesCompiled(Object compiled, String normalizedRequestPath) {
        if (compiled == null) {
            return false;
        }
        if (compiled instanceof PathPattern pathPattern) {
            return pathPattern.matches(PathContainer.parsePath(normalizedRequestPath));
        }
        if (compiled instanceof Pattern pattern) {
            return pattern.matcher(normalizedRequestPath).matches();
        }
        throw new IllegalArgumentException("Unknown compiled matcher type: " + compiled.getClass());
    }
}

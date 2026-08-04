package com.mockboard.logging;

import java.util.Locale;

/**
 * How complete a call-log seed is for Try Match (D-11). API JSON uses lowercase snake_case values.
 */
public enum SeedCompleteness {
    METHOD_PATH_ONLY,
    QUERY_HEADERS,
    BODY_PARTIAL,
    BODY_FULL;

    public String toApiValue() {
        return switch (this) {
            case METHOD_PATH_ONLY -> "method_path_only";
            case QUERY_HEADERS -> "query_headers";
            case BODY_PARTIAL -> "body_partial";
            case BODY_FULL -> "body_full";
        };
    }

    public static SeedCompleteness fromApiValue(String value) {
        if (value == null) {
            throw new IllegalArgumentException("seedCompleteness is required");
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "method_path_only" -> METHOD_PATH_ONLY;
            case "query_headers" -> QUERY_HEADERS;
            case "body_partial" -> BODY_PARTIAL;
            case "body_full" -> BODY_FULL;
            default -> throw new IllegalArgumentException("Unknown seedCompleteness: " + value);
        };
    }
}

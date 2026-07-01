package com.mockboard.logging;

import java.util.Locale;

/**
 * Explicit dispatch outcome for call logs (D-12/D-13). API JSON uses lowercase snake_case values.
 */
public enum LogOutcome {
    MATCHED,
    CATCHALL,
    GLOBAL_FALLBACK,
    NO_MATCH,
    DELAY_SATURATED;

    public String toApiValue() {
        return switch (this) {
            case MATCHED -> "matched";
            case CATCHALL -> "catchall";
            case GLOBAL_FALLBACK -> "global_fallback";
            case NO_MATCH -> "no_match";
            case DELAY_SATURATED -> "delay_saturated";
        };
    }

    public static LogOutcome fromApiValue(String value) {
        if (value == null) {
            throw new IllegalArgumentException("outcome is required");
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "matched" -> MATCHED;
            case "catchall" -> CATCHALL;
            case "global_fallback" -> GLOBAL_FALLBACK;
            case "no_match" -> NO_MATCH;
            case "delay_saturated" -> DELAY_SATURATED;
            default -> throw new IllegalArgumentException("Unknown outcome: " + value);
        };
    }
}

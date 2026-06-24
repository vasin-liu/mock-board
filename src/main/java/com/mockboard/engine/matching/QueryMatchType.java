package com.mockboard.engine.matching;

/**
 * Query parameter match semantics (D-19).
 */
public enum QueryMatchType {
    EXACT,
    REGEX,
    PRESENT,
    ABSENT
}

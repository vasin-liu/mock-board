package com.mockboard.engine.matching;

/**
 * Classification of a mock endpoint path pattern (D-01).
 */
public enum PathType {
    EXACT,
    PARAM,
    WILDCARD,
    REGEX
}

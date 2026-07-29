package com.mockboard.engine.matching;

/**
 * Operators for {@link BodyMatchType#JSON_ASSERT} path asserts (D-03).
 */
public enum JsonAssertOp {
    EXISTS,
    NOT_EXISTS,
    EMPTY,
    NOT_EMPTY,
    EQ,
    CONTAINS,
    REGEX
}

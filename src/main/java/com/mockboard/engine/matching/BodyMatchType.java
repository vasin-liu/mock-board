package com.mockboard.engine.matching;

/**
 * Body match semantics (MATCH-05).
 */
public enum BodyMatchType {
    JSON_EQUAL,
    JSON_SUBSET,
    JSON_PATH,
    JSON_ASSERT,
    CONTAINS,
    REGEX,
    MULTIPART_FIELDS
}

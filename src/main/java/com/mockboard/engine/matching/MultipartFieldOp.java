package com.mockboard.engine.matching;

/**
 * Operators for {@link BodyMatchType#MULTIPART_FIELDS} field rules (D-09).
 * FILENAME_CONTAINS and REGEX deferred (Phase 24 / out of Phase 23 scope).
 */
public enum MultipartFieldOp {
    PRESENT,
    EQUALS,
    CONTAINS,
    FILENAME_EQUALS
}

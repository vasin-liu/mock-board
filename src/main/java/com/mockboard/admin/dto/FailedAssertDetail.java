package com.mockboard.admin.dto;

/**
 * Structured failed body-assert / body-rule detail for panel near-miss (NEAR-02, D-06/D-07).
 *
 * <p>JSON_ASSERT rows carry groupIndex/path/op/expected/actual; non-assert body types use
 * {@code type} + {@code summary} with {@code groupIndex = -1}.
 */
public record FailedAssertDetail(
        int groupIndex,
        String path,
        String op,
        String expected,
        String actual,
        String summary,
        String type) {

    public FailedAssertDetail {
        // Immutable record — no defensive copies needed for scalar/String fields
    }

    /** JSON_ASSERT failure row. */
    public static FailedAssertDetail assertFailure(
            int groupIndex, String path, String op, String expected, String actual, String summary) {
        return new FailedAssertDetail(groupIndex, path, op, expected, actual, summary, "JSON_ASSERT");
    }

    /** Non-assert body rule failure (JSON_EQUAL / CONTAINS / …). */
    public static FailedAssertDetail bodyTypeFailure(String type, String summary) {
        return new FailedAssertDetail(-1, null, null, null, null, summary, type);
    }

    /** MULTIPART_FIELDS field / overflow failure row (D-12). */
    public static FailedAssertDetail multipartFieldFailure(
            String path, String op, String expected, String actual, String summary) {
        return new FailedAssertDetail(-1, path, op, expected, actual, summary, "MULTIPART_FIELDS");
    }
}

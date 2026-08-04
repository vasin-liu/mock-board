package com.mockboard.logging;

import java.util.List;
import java.util.Map;

/**
 * Nested immutable request snapshot payload for {@code CallLogEvent} (D-06).
 *
 * <p>RED stub — Task 2 fills defensive copies and real capture semantics.
 */
public record RequestSnapshotPayload(
        Map<String, List<String>> query,
        Map<String, String> headers,
        String bodyText,
        boolean present,
        boolean truncated) {}

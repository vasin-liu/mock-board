package com.mockboard.logging;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Nested immutable request snapshot payload for {@code CallLogEvent} (D-06).
 *
 * <p>Defensive {@link Map#copyOf} / list copies match {@link AttributionPayload} null-safe empties.
 */
public record RequestSnapshotPayload(
        Map<String, List<String>> query,
        Map<String, String> headers,
        String bodyText,
        boolean present,
        boolean truncated) {

    public RequestSnapshotPayload {
        query = copyQuery(query);
        headers = headers != null ? Map.copyOf(headers) : Map.of();
    }

    private static Map<String, List<String>> copyQuery(Map<String, List<String>> query) {
        if (query == null || query.isEmpty()) {
            return Map.of();
        }
        Map<String, List<String>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : query.entrySet()) {
            List<String> values = entry.getValue();
            copy.put(entry.getKey(), values != null ? List.copyOf(values) : List.of());
        }
        return Map.copyOf(copy);
    }
}

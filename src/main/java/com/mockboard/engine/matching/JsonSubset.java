package com.mockboard.engine.matching;

import tools.jackson.databind.JsonNode;

/**
 * Recursive JSON subset comparison for body matching (D-21 SUBSET).
 */
public final class JsonSubset {

    private JsonSubset() {
    }

    public static boolean contains(JsonNode actual, JsonNode expected) {
        if (expected == null || expected.isNull()) {
            return actual == null || actual.isNull();
        }
        if (actual == null || actual.isNull()) {
            return false;
        }
        if (expected.isObject()) {
            if (!actual.isObject()) {
                return false;
            }
            for (var entry : expected.properties()) {
                JsonNode actualValue = actual.get(entry.getKey());
                if (actualValue == null || !contains(actualValue, entry.getValue())) {
                    return false;
                }
            }
            return true;
        }
        if (expected.isArray()) {
            if (!actual.isArray() || actual.size() < expected.size()) {
                return false;
            }
            for (int i = 0; i < expected.size(); i++) {
                if (!contains(actual.get(i), expected.get(i))) {
                    return false;
                }
            }
            return true;
        }
        return actual.equals(expected);
    }
}

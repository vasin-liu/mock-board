package com.mockboard.engine.matching;

import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.PathNotFoundException;
import com.mockboard.dispatch.RequestBodyReader.BodySnapshot;
import com.mockboard.domain.MockConfig;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.regex.Pattern;

/**
 * Body-dimension matcher (MATCH-05, D-20/D-21/D-22/D-26).
 */
public final class BodyMatcher {

    private BodyMatcher() {
    }

    public static boolean matches(
            MockConfig.BodyRule rule,
            BodySnapshot snapshot,
            ObjectMapper objectMapper) {
        return matches(rule, snapshot, objectMapper, null);
    }

    public static boolean matches(
            MockConfig.BodyRule rule,
            BodySnapshot snapshot,
            ObjectMapper objectMapper,
            Pattern compiledRegex) {
        if (rule == null) {
            return true;
        }
        if (snapshot == null) {
            return matchesNullSnapshot(rule);
        }

        return switch (rule.type()) {
            case JSON_EQUAL -> jsonEqual(rule, snapshot, objectMapper);
            case JSON_SUBSET -> jsonSubset(rule, snapshot, objectMapper);
            case JSON_PATH -> jsonPath(rule, snapshot);
            case JSON_ASSERT -> false; // plan 13-02 implements jsonAssert
            case CONTAINS -> snapshot.decodedText().contains(rule.value());
            case REGEX -> matchesRegex(snapshot.decodedText(), rule.value(), compiledRegex);
        };
    }

    private static boolean matchesNullSnapshot(MockConfig.BodyRule rule) {
        if (rule.type() == BodyMatchType.JSON_EQUAL && ("{}".equals(rule.value()) || rule.value() == null)) {
            return true;
        }
        return false;
    }

    private static boolean jsonEqual(MockConfig.BodyRule rule, BodySnapshot snapshot, ObjectMapper objectMapper) {
        try {
            JsonNode actual = objectMapper.readTree(snapshot.decodedText());
            JsonNode expected = objectMapper.readTree(rule.value());
            return actual.equals(expected);
        } catch (JacksonException ex) {
            return false;
        }
    }

    private static boolean jsonSubset(MockConfig.BodyRule rule, BodySnapshot snapshot, ObjectMapper objectMapper) {
        try {
            JsonNode actual = objectMapper.readTree(snapshot.decodedText());
            JsonNode expected = objectMapper.readTree(rule.value());
            return JsonSubset.contains(actual, expected);
        } catch (JacksonException ex) {
            return false;
        }
    }

    private static boolean jsonPath(MockConfig.BodyRule rule, BodySnapshot snapshot) {
        try {
            Object result = JsonPath.read(snapshot.decodedText(), rule.value());
            if (result == null) {
                return false;
            }
            if (result instanceof String s) {
                return !s.isEmpty();
            }
            if (result instanceof java.util.Collection<?> collection) {
                return !collection.isEmpty();
            }
            if (result instanceof java.util.Map<?, ?> map) {
                return !map.isEmpty();
            }
            return true;
        } catch (PathNotFoundException ex) {
            return false;
        }
    }

    private static boolean matchesRegex(String text, String regex, Pattern compiledRegex) {
        if (regex == null) {
            return false;
        }
        Pattern pattern = compiledRegex != null ? compiledRegex : Pattern.compile(regex);
        return pattern.matcher(text).matches();
    }
}

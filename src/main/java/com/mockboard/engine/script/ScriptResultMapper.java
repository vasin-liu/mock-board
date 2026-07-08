package com.mockboard.engine.script;

import org.graalvm.polyglot.Value;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalInt;

/**
 * Maps GraalJS return values to {@link ScriptResult} using the polyglot {@link Value} API (D-01–D-06).
 */
public final class ScriptResultMapper {

    private ScriptResultMapper() {}

    public record BranchDefaults(String contentType, Integer statusCode) {}

    public static ScriptResult map(Value value, BranchDefaults defaults, ObjectMapper objectMapper) {
        BranchDefaults branchDefaults = defaults != null ? defaults : new BranchDefaults(null, null);
        if (value == null || value.isNull()) {
            return emptyResult(null);
        }
        if (value.isString() || value.isNumber() || value.isBoolean()) {
            return primitiveBody(value);
        }
        if (value.hasMembers()) {
            return mapObject(value, branchDefaults, objectMapper);
        }
        return primitiveBody(value);
    }

    private static ScriptResult mapObject(
            Value value, BranchDefaults defaults, ObjectMapper objectMapper) {
        OptionalInt status = OptionalInt.empty();
        if (value.hasMember("status")) {
            Value statusValue = value.getMember("status");
            if (!statusValue.isNull()) {
                status = OptionalInt.of(statusValue.asInt());
            }
        }

        Map<String, String> headers = extractHeaders(value);
        byte[] bodyBytes = extractBodyBytes(value, objectMapper);
        boolean objectBody =
                value.hasMember("body")
                        && !value.getMember("body").isNull()
                        && value.getMember("body").hasMembers();
        String contentType = resolveContentType(headers, objectBody, defaults.contentType());
        return new ScriptResult(status, headers, bodyBytes, contentType);
    }

    private static ScriptResult primitiveBody(org.graalvm.polyglot.Value value) {
        String text;
        if (value.isString()) {
            text = value.asString();
        } else if (value.isBoolean()) {
            text = Boolean.toString(value.asBoolean());
        } else if (value.isNumber()) {
            text = value.fitsInLong() ? Long.toString(value.asLong()) : Double.toString(value.asDouble());
        } else {
            text = value.toString();
        }
        return new ScriptResult(
                OptionalInt.empty(),
                Map.of(),
                text.getBytes(StandardCharsets.UTF_8),
                null);
    }

    private static ScriptResult emptyResult(String contentType) {
        return new ScriptResult(OptionalInt.empty(), Map.of(), new byte[0], contentType);
    }

    private static Map<String, String> extractHeaders(Value value) {
        if (!value.hasMember("headers")) {
            return Map.of();
        }
        Value headersValue = value.getMember("headers");
        if (headersValue.isNull()) {
            return Map.of();
        }
        if (!headersValue.hasMembers() && !headersValue.hasHashEntries()) {
            return Map.of();
        }
        Map<String, String> headers = new LinkedHashMap<>();
        for (String key : headersValue.getMemberKeys()) {
            Value headerValue = headersValue.getMember(key);
            headers.put(key, headerValue.isNull() ? "" : headerValue.asString());
        }
        return Map.copyOf(headers);
    }

    private static byte[] extractBodyBytes(Value value, ObjectMapper objectMapper) {
        if (!value.hasMember("body")) {
            return new byte[0];
        }
        Value bodyValue = value.getMember("body");
        if (bodyValue.isNull()) {
            return new byte[0];
        }
        if (bodyValue.isString()) {
            return bodyValue.asString().getBytes(StandardCharsets.UTF_8);
        }
        try {
            JsonNode node = valueToJsonNode(bodyValue, objectMapper);
            return objectMapper.writeValueAsBytes(node);
        } catch (JacksonException ex) {
            throw new ScriptRenderException("Failed to serialize script body: " + ex.getMessage(), ex);
        }
    }

    private static String resolveContentType(
            Map<String, String> headers, boolean objectBody, String branchContentType) {
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if ("content-type".equalsIgnoreCase(entry.getKey())) {
                String headerValue = entry.getValue();
                if (headerValue != null && !headerValue.isBlank()) {
                    return headerValue;
                }
            }
        }
        if (objectBody) {
            return "application/json";
        }
        return branchContentType;
    }

    private static JsonNode valueToJsonNode(Value value, ObjectMapper objectMapper) {
        if (value.isNull()) {
            return objectMapper.nullNode();
        }
        if (value.isBoolean()) {
            return objectMapper.getNodeFactory().booleanNode(value.asBoolean());
        }
        if (value.isNumber()) {
            if (value.fitsInLong()) {
                return objectMapper.getNodeFactory().numberNode(value.asLong());
            }
            return objectMapper.getNodeFactory().numberNode(value.asDouble());
        }
        if (value.isString()) {
            return objectMapper.getNodeFactory().textNode(value.asString());
        }
        if (value.hasArrayElements()) {
            ArrayNode array = objectMapper.createArrayNode();
            for (long i = 0; i < value.getArraySize(); i++) {
                array.add(valueToJsonNode(value.getArrayElement(i), objectMapper));
            }
            return array;
        }
        if (value.hasHashEntries() || value.hasMembers()) {
            ObjectNode object = objectMapper.createObjectNode();
            for (String key : value.getMemberKeys()) {
                object.set(key, valueToJsonNode(value.getMember(key), objectMapper));
            }
            return object;
        }
        return objectMapper.getNodeFactory().textNode(value.toString());
    }
}

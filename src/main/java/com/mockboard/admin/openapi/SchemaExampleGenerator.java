package com.mockboard.admin.openapi;

import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Deterministic OAS schema → compact JSON string for draft {@code STATIC} bodies (D-10).
 *
 * <p>Prefers MediaType/Schema examples before walking the schema graph. Resolves {@code $ref} via
 * a components map with max depth 8; cycles emit {@code null}. Does not use Datafaker or
 * swagger-inflector.
 */
public final class SchemaExampleGenerator {

    private static final int MAX_REF_DEPTH = 8;
    private static final String FIXED_UUID = "00000000-0000-4000-8000-000000000000";
    private static final String FIXED_DATE_TIME = "2020-01-01T00:00:00Z";
    private static final String FIXED_EMAIL = "user@example.com";
    private static final String ADDITIONAL_PROP_KEY = "additionalProp1";

    private final ObjectMapper objectMapper;

    public SchemaExampleGenerator() {
        this(new ObjectMapper());
    }

    public SchemaExampleGenerator(ObjectMapper objectMapper) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
    }

    /**
     * Prefer {@code application/json} MediaType when selecting from an ApiResponse; else first
     * media type. Non-JSON schema-only bodies may yield an empty string (RESEARCH open Q2).
     */
    public MediaBody bodyFromApiResponse(ApiResponse response, Map<String, Schema> schemas) {
        if (response == null) {
            return new MediaBody("application/json", "{}");
        }
        Content content = response.getContent();
        if (content == null || content.isEmpty()) {
            return new MediaBody("application/json", "{}");
        }
        Map.Entry<String, MediaType> selected = selectMediaType(content);
        String contentType = selected.getKey();
        MediaType mediaType = selected.getValue();
        boolean json = isJsonContentType(contentType);
        if (!json && !hasExplicitExample(mediaType)) {
            return new MediaBody(contentType, "");
        }
        return new MediaBody(contentType, fromMediaType(mediaType, schemas));
    }

    public String fromApiResponse(ApiResponse response, Map<String, Schema> schemas) {
        return bodyFromApiResponse(response, schemas).body();
    }

    public String fromMediaType(MediaType mediaType, Map<String, Schema> schemas) {
        if (mediaType == null) {
            return "null";
        }
        Object example = mediaType.getExample();
        if (example != null || mediaType.getExampleSetFlag()) {
            return writeCompact(example);
        }
        Map<String, Example> examples = mediaType.getExamples();
        if (examples != null && !examples.isEmpty()) {
            Example first = examples.values().iterator().next();
            if (first != null) {
                return writeCompact(first.getValue());
            }
        }
        return generate(mediaType.getSchema(), schemas);
    }

    public String generate(Schema<?> schema, Map<String, Schema> schemas) {
        Map<String, Schema> components = schemas != null ? schemas : Map.of();
        Object value = walk(schema, components, new ArrayDeque<>(), 0);
        return writeCompact(value);
    }

    private Object walk(
            Schema<?> schema, Map<String, Schema> components, Deque<String> refStack, int depth) {
        if (schema == null) {
            return null;
        }

        String ref = schema.get$ref();
        if (ref != null && !ref.isBlank()) {
            if (depth >= MAX_REF_DEPTH) {
                return null;
            }
            String name = refName(ref);
            if (refStack.contains(name)) {
                return null;
            }
            Schema<?> resolved = components.get(name);
            if (resolved == null) {
                return null;
            }
            refStack.push(name);
            try {
                return walk(resolved, components, refStack, depth + 1);
            } finally {
                refStack.pop();
            }
        }

        if (schema.getExample() != null || schema.getExampleSetFlag()) {
            return schema.getExample();
        }
        List<?> schemaExamples = schema.getExamples();
        if (schemaExamples != null && !schemaExamples.isEmpty()) {
            return schemaExamples.getFirst();
        }

        List<Schema> allOf = schema.getAllOf();
        if (allOf != null && !allOf.isEmpty()) {
            return mergeAllOf(allOf, components, refStack, depth);
        }
        List<Schema> oneOf = schema.getOneOf();
        if (oneOf != null && !oneOf.isEmpty()) {
            return walk(oneOf.getFirst(), components, refStack, depth);
        }
        List<Schema> anyOf = schema.getAnyOf();
        if (anyOf != null && !anyOf.isEmpty()) {
            return walk(anyOf.getFirst(), components, refStack, depth);
        }

        List<?> enumValues = schema.getEnum();
        if (enumValues != null && !enumValues.isEmpty()) {
            return enumValues.getFirst();
        }

        String type = resolveType(schema);
        return switch (type) {
            case "object" -> walkObject(schema, components, refStack, depth);
            case "array" -> walkArray(schema, components, refStack, depth);
            case "integer" -> 0;
            case "number" -> 0.0;
            case "boolean" -> false;
            case "null" -> null;
            case "string" -> stringPlaceholder(schema.getFormat());
            default -> walkObject(schema, components, refStack, depth);
        };
    }

    private Map<String, Object> walkObject(
            Schema<?> schema, Map<String, Schema> components, Deque<String> refStack, int depth) {
        Map<String, Object> out = new LinkedHashMap<>();
        Map<String, Schema> properties = schema.getProperties();
        if (properties != null) {
            List<String> keys = orderedPropertyKeys(schema, properties.keySet());
            for (String key : keys) {
                out.put(key, walk(properties.get(key), components, refStack, depth));
            }
        }
        Object additional = schema.getAdditionalProperties();
        if (additional instanceof Schema<?> additionalSchema) {
            out.put(
                    ADDITIONAL_PROP_KEY,
                    walk(additionalSchema, components, refStack, depth));
        }
        // Boolean TRUE/FALSE → omit extras (rule 9)
        return out;
    }

    private List<Object> walkArray(
            Schema<?> schema, Map<String, Schema> components, Deque<String> refStack, int depth) {
        Schema<?> items = schema.getItems();
        if (items == null) {
            return List.of();
        }
        List<Object> list = new ArrayList<>(1);
        list.add(walk(items, components, refStack, depth));
        return list;
    }

    private Object mergeAllOf(
            List<Schema> allOf,
            Map<String, Schema> components,
            Deque<String> refStack,
            int depth) {
        Map<String, Object> merged = new LinkedHashMap<>();
        Object lastNonObject = null;
        boolean sawObject = false;
        for (Schema<?> part : allOf) {
            Object generated = walk(part, components, refStack, depth);
            if (generated instanceof Map<?, ?> map) {
                sawObject = true;
                for (Map.Entry<?, ?> e : map.entrySet()) {
                    merged.put(String.valueOf(e.getKey()), e.getValue());
                }
            } else {
                lastNonObject = generated;
            }
        }
        return sawObject ? merged : lastNonObject;
    }

    private static List<String> orderedPropertyKeys(Schema<?> schema, Set<String> propertyNames) {
        List<String> ordered = new ArrayList<>(propertyNames.size());
        List<String> required = schema.getRequired();
        if (required != null) {
            for (String r : required) {
                if (propertyNames.contains(r) && !ordered.contains(r)) {
                    ordered.add(r);
                }
            }
        }
        for (String name : propertyNames) {
            if (!ordered.contains(name)) {
                ordered.add(name);
            }
        }
        return ordered;
    }

    private static String resolveType(Schema<?> schema) {
        String type = schema.getType();
        if (type != null && !type.isBlank()) {
            return type.toLowerCase(Locale.ROOT);
        }
        Set<String> types = schema.getTypes();
        if (types != null && !types.isEmpty()) {
            for (String candidate : List.of("object", "array", "string", "number", "integer", "boolean", "null")) {
                if (containsIgnoreCase(types, candidate)) {
                    return candidate;
                }
            }
            return types.iterator().next().toLowerCase(Locale.ROOT);
        }
        if (schema.getProperties() != null || schema.getAdditionalProperties() != null) {
            return "object";
        }
        if (schema.getItems() != null) {
            return "array";
        }
        return "object";
    }

    private static boolean containsIgnoreCase(Collection<String> values, String needle) {
        for (String v : values) {
            if (v != null && v.equalsIgnoreCase(needle)) {
                return true;
            }
        }
        return false;
    }

    private static String stringPlaceholder(String format) {
        if (format == null) {
            return "";
        }
        return switch (format.toLowerCase(Locale.ROOT)) {
            case "uuid" -> FIXED_UUID;
            case "date-time", "date_time" -> FIXED_DATE_TIME;
            case "email" -> FIXED_EMAIL;
            default -> "";
        };
    }

    private static String refName(String ref) {
        int idx = ref.lastIndexOf('/');
        return idx >= 0 ? ref.substring(idx + 1) : ref;
    }

    private static Map.Entry<String, MediaType> selectMediaType(Content content) {
        MediaType json = content.get("application/json");
        if (json != null) {
            return Map.entry("application/json", json);
        }
        for (String key : content.keySet()) {
            if (isJsonContentType(key)) {
                return Map.entry(key, content.get(key));
            }
        }
        return content.entrySet().iterator().next();
    }

    private static boolean isJsonContentType(String contentType) {
        if (contentType == null) {
            return false;
        }
        String lower = contentType.toLowerCase(Locale.ROOT);
        return lower.equals("application/json")
                || lower.endsWith("+json")
                || lower.startsWith("application/json;");
    }

    private static boolean hasExplicitExample(MediaType mediaType) {
        if (mediaType == null) {
            return false;
        }
        if (mediaType.getExample() != null || mediaType.getExampleSetFlag()) {
            return true;
        }
        Map<String, Example> examples = mediaType.getExamples();
        return examples != null && !examples.isEmpty();
    }

    private String writeCompact(Object value) {
        if (value == null) {
            return "null";
        }
        // swagger-parser may return Jackson 2 JsonNodes; tools.jackson would bean-serialize them.
        if (value instanceof tools.jackson.databind.JsonNode node) {
            return node.toString();
        }
        String className = value.getClass().getName();
        if (className.startsWith("com.fasterxml.jackson.databind")) {
            return value.toString();
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException e) {
            throw new IllegalStateException("Failed to serialize example JSON", e);
        }
    }

    /** Selected content type + body string for a response. */
    public record MediaBody(String contentType, String body) {}
}

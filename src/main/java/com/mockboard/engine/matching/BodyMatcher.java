package com.mockboard.engine.matching;

import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.JsonPathException;
import com.jayway.jsonpath.PathNotFoundException;
import com.mockboard.admin.dto.FailedAssertDetail;
import com.mockboard.dispatch.RequestBodyReader;
import com.mockboard.dispatch.RequestBodyReader.BodySnapshot;
import com.mockboard.domain.MockConfig;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
            case JSON_ASSERT -> jsonAssert(rule, snapshot, objectMapper);
            case CONTAINS -> snapshot.decodedText().contains(rule.value());
            case REGEX -> matchesRegex(snapshot.decodedText(), rule.value(), compiledRegex);
            case MULTIPART_FIELDS -> multipartFields(rule, snapshot);
        };
    }

    /**
     * Body-level diagnose for all {@link BodyMatchType}s (NEAR-02). JSON_ASSERT delegates to
     * {@link #diagnoseJsonAssert}; other types emit a single {@code type}+{@code summary} object
     * on failure (groupIndex=-1).
     */
    public static List<FailedAssertDetail> diagnose(
            MockConfig.BodyRule rule, BodySnapshot snapshot, ObjectMapper objectMapper) {
        return diagnose(rule, snapshot, objectMapper, null);
    }

    public static List<FailedAssertDetail> diagnose(
            MockConfig.BodyRule rule,
            BodySnapshot snapshot,
            ObjectMapper objectMapper,
            Pattern compiledRegex) {
        if (rule == null) {
            return List.of();
        }
        if (rule.type() == BodyMatchType.JSON_ASSERT) {
            return diagnoseJsonAssert(rule, snapshot, objectMapper);
        }
        if (rule.type() == BodyMatchType.MULTIPART_FIELDS) {
            return diagnoseMultipartFields(rule, snapshot);
        }
        try {
            if (matches(rule, snapshot, objectMapper, compiledRegex)) {
                return List.of();
            }
            return List.of(FailedAssertDetail.bodyTypeFailure(rule.type().name(), summarizeBodyMiss(rule)));
        } catch (RuntimeException ex) {
            // Soft-miss parity with matches() — never throw from diagnose (T-21-02)
            return List.of(FailedAssertDetail.bodyTypeFailure(rule.type().name(), summarizeBodyMiss(rule)));
        }
    }

    private static String summarizeBodyMiss(MockConfig.BodyRule rule) {
        String value = rule.value() != null ? rule.value() : "";
        return switch (rule.type()) {
            case JSON_EQUAL -> "请求体 JSON 不完全等于期望";
            case JSON_SUBSET -> "请求体 JSON 不包含期望子集";
            case JSON_PATH -> "JSONPath 未命中或结果为空：" + value;
            case CONTAINS -> "请求体不包含：" + value;
            case REGEX -> "请求体不匹配正则：" + value;
            case JSON_ASSERT -> "JSON 断言未通过";
            case MULTIPART_FIELDS -> "multipart 字段规则未命中";
        };
    }

    /**
     * Diagnose JSON_ASSERT failures using the same {@link #evalOne} as {@link #jsonAssert}
     * (D-06). Returns empty when the body matches or cannot be diagnosed without throwing.
     *
     * <p>For {@code assertGroups}: pick the group with fewest failures (D-07); summaries use
     * 组间或 / 组内且 vocabulary when reporting OR-group misses.
     */
    public static List<FailedAssertDetail> diagnoseJsonAssert(
            MockConfig.BodyRule rule, BodySnapshot snapshot, ObjectMapper objectMapper) {
        if (rule == null || rule.type() != BodyMatchType.JSON_ASSERT) {
            return List.of();
        }
        if (snapshot == null || snapshot.decodedText() == null) {
            return List.of();
        }
        try {
            objectMapper.readTree(snapshot.decodedText());
            String body = snapshot.decodedText();

            List<List<MockConfig.BodyAssert>> groups = rule.assertGroups();
            if (groups != null && !groups.isEmpty()) {
                return diagnoseAssertGroups(groups, body, objectMapper);
            }

            List<MockConfig.BodyAssert> asserts = rule.asserts();
            if (asserts == null || asserts.isEmpty()) {
                return List.of();
            }
            return diagnoseFlatAsserts(asserts, body, objectMapper);
        } catch (JacksonException | JsonPathException | IllegalArgumentException ex) {
            return List.of();
        }
    }

    private static List<FailedAssertDetail> diagnoseFlatAsserts(
            List<MockConfig.BodyAssert> asserts, String body, ObjectMapper objectMapper) {
        List<FailedAssertDetail> failures = new ArrayList<>();
        for (MockConfig.BodyAssert row : asserts) {
            if (!evalOne(row, body, objectMapper)) {
                failures.add(toDetail(0, row, body, false, false));
            }
        }
        return List.copyOf(failures);
    }

    private static List<FailedAssertDetail> diagnoseAssertGroups(
            List<List<MockConfig.BodyAssert>> groups, String body, ObjectMapper objectMapper) {
        int bestIndex = -1;
        int bestFailureCount = Integer.MAX_VALUE;
        int nonEmptyGroupCount = 0;

        for (int i = 0; i < groups.size(); i++) {
            List<MockConfig.BodyAssert> group = groups.get(i);
            if (group == null || group.isEmpty()) {
                continue;
            }
            nonEmptyGroupCount++;
            int failures = 0;
            for (MockConfig.BodyAssert row : group) {
                if (!evalOne(row, body, objectMapper)) {
                    failures++;
                }
            }
            if (failures == 0) {
                return List.of();
            }
            if (failures < bestFailureCount) {
                bestFailureCount = failures;
                bestIndex = i;
            }
        }

        if (bestIndex < 0) {
            return List.of();
        }

        boolean multiGroup = nonEmptyGroupCount > 1;
        List<FailedAssertDetail> result = new ArrayList<>();
        boolean firstFailure = true;
        for (MockConfig.BodyAssert row : groups.get(bestIndex)) {
            if (!evalOne(row, body, objectMapper)) {
                result.add(toDetail(bestIndex, row, body, multiGroup && firstFailure, true));
                firstFailure = false;
            }
        }
        return List.copyOf(result);
    }

    private static FailedAssertDetail toDetail(
            int groupIndex,
            MockConfig.BodyAssert row,
            String body,
            boolean orPreface,
            boolean withinGroupAnd) {
        String opName = row.op() != null ? row.op().name() : "";
        String expected = row.value();
        String actual = readActual(body, row.path());
        String core = String.format(
                Locale.ROOT,
                "%s %s 期望=%s 实际=%s",
                row.path() != null ? row.path() : "",
                opName,
                expected != null ? expected : "",
                actual != null ? actual : "«缺失»");
        String summary;
        if (orPreface) {
            summary = "组间或：最接近的一组仍失败（组内且）— " + core;
        } else if (withinGroupAnd) {
            summary = "组内且：" + core;
        } else {
            summary = core;
        }
        return FailedAssertDetail.assertFailure(groupIndex, row.path(), opName, expected, actual, summary);
    }

    private static String readActual(String body, String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        try {
            Object result = JsonPath.read(body, path);
            if (result == null) {
                return "null";
            }
            return String.valueOf(result);
        } catch (JsonPathException | IllegalArgumentException ex) {
            return null;
        }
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

    /**
     * OR across assert groups (AND within group) when assertGroups is non-empty (D-02/D-06);
     * otherwise AND-fold over flat asserts (v2.1 compat).
     */
    private static boolean jsonAssert(MockConfig.BodyRule rule, BodySnapshot snapshot, ObjectMapper objectMapper) {
        List<List<MockConfig.BodyAssert>> groups = rule.assertGroups();
        if (groups != null && !groups.isEmpty()) {
            try {
                objectMapper.readTree(snapshot.decodedText());
                for (List<MockConfig.BodyAssert> group : groups) {
                    if (group == null || group.isEmpty()) {
                        continue;
                    }
                    if (andGroup(group, snapshot.decodedText(), objectMapper)) {
                        return true;
                    }
                }
                return false;
            } catch (JacksonException | JsonPathException | IllegalArgumentException ex) {
                return false;
            }
        }

        List<MockConfig.BodyAssert> asserts = rule.asserts();
        if (asserts == null || asserts.isEmpty()) {
            return false;
        }
        try {
            // Fail-fast on non-JSON bodies (D-09)
            objectMapper.readTree(snapshot.decodedText());
            for (MockConfig.BodyAssert assertRow : asserts) {
                if (!evalOne(assertRow, snapshot.decodedText(), objectMapper)) {
                    return false;
                }
            }
            return true;
        } catch (JacksonException | JsonPathException | IllegalArgumentException ex) {
            // PatternSyntaxException extends IllegalArgumentException — covered here (T-13-03)
            return false;
        }
    }

    private static boolean andGroup(
            List<MockConfig.BodyAssert> group, String body, ObjectMapper objectMapper) {
        for (MockConfig.BodyAssert row : group) {
            if (!evalOne(row, body, objectMapper)) {
                return false;
            }
        }
        return true;
    }

    private static boolean evalOne(MockConfig.BodyAssert assertRow, String body, ObjectMapper objectMapper) {
        JsonAssertOp op = assertRow.op();
        if (op == null || assertRow.path() == null || assertRow.path().isBlank()) {
            return false;
        }
        return switch (op) {
            case EXISTS -> evalExists(body, assertRow.path());
            case NOT_EXISTS -> evalNotExists(body, assertRow.path());
            case EMPTY -> evalEmpty(body, assertRow.path());
            case NOT_EMPTY -> evalNotEmpty(body, assertRow.path());
            case EQ -> evalEq(body, assertRow.path(), assertRow.value(), objectMapper);
            case CONTAINS -> evalContains(body, assertRow.path(), assertRow.value(), objectMapper);
            case REGEX -> evalRegex(body, assertRow.path(), assertRow.value());
        };
    }

    private static boolean evalExists(String body, String path) {
        try {
            Object result = JsonPath.read(body, path);
            return result != null;
        } catch (PathNotFoundException ex) {
            return false;
        }
    }

    private static boolean evalNotExists(String body, String path) {
        try {
            Object result = JsonPath.read(body, path);
            return result == null;
        } catch (PathNotFoundException ex) {
            return true;
        }
    }

    private static boolean evalEmpty(String body, String path) {
        Object result;
        try {
            result = JsonPath.read(body, path);
        } catch (PathNotFoundException ex) {
            return false;
        }
        if (result instanceof String s) {
            return s.isEmpty();
        }
        if (result instanceof Collection<?> collection) {
            return collection.isEmpty();
        }
        if (result instanceof Map<?, ?> map) {
            return map.isEmpty();
        }
        return false;
    }

    private static boolean evalNotEmpty(String body, String path) {
        Object result;
        try {
            result = JsonPath.read(body, path);
        } catch (PathNotFoundException ex) {
            return false;
        }
        if (result == null) {
            return false;
        }
        if (result instanceof String s) {
            return !s.isEmpty();
        }
        if (result instanceof Collection<?> collection) {
            return !collection.isEmpty();
        }
        if (result instanceof Map<?, ?> map) {
            return !map.isEmpty();
        }
        // Number / Boolean non-null → match (D-05)
        return result instanceof Number || result instanceof Boolean;
    }

    private static boolean evalEq(String body, String path, String expectedJson, ObjectMapper objectMapper) {
        if (expectedJson == null) {
            return false;
        }
        Object result;
        try {
            result = JsonPath.read(body, path);
        } catch (PathNotFoundException ex) {
            return false;
        }
        JsonNode expected = objectMapper.readTree(expectedJson);
        JsonNode actual = toJsonNode(result, objectMapper);
        return actual.equals(expected);
    }

    private static JsonNode toJsonNode(Object result, ObjectMapper objectMapper) {
        if (result instanceof JsonNode node) {
            return node;
        }
        // Bridge Jayway Map/List/scalars to tree equality (A3)
        try {
            return objectMapper.valueToTree(result);
        } catch (IllegalArgumentException ex) {
            return objectMapper.readTree(objectMapper.writeValueAsString(result));
        }
    }

    private static boolean evalContains(String body, String path, String value, ObjectMapper objectMapper) {
        if (value == null) {
            return false;
        }
        Object result;
        try {
            result = JsonPath.read(body, path);
        } catch (PathNotFoundException ex) {
            return false;
        }
        if (result instanceof String s) {
            return s.contains(value);
        }
        if (result instanceof Collection<?> collection) {
            return collectionContains(collection, value, objectMapper);
        }
        // Object / other types → soft no-match (D-05 / D-09)
        return false;
    }

    private static boolean collectionContains(Collection<?> collection, String value, ObjectMapper objectMapper) {
        Object needle = parseJsonOrString(value, objectMapper);
        for (Object element : collection) {
            if (elementEquals(element, needle, objectMapper)) {
                return true;
            }
        }
        return false;
    }

    private static Object parseJsonOrString(String value, ObjectMapper objectMapper) {
        try {
            JsonNode node = objectMapper.readTree(value);
            if (node.isValueNode()) {
                if (node.isTextual()) {
                    return node.stringValue();
                }
                if (node.isNumber()) {
                    return node.numberValue();
                }
                if (node.isBoolean()) {
                    return node.booleanValue();
                }
                if (node.isNull()) {
                    return null;
                }
            }
            return objectMapper.treeToValue(node, Object.class);
        } catch (JacksonException | IllegalArgumentException ex) {
            return value;
        }
    }

    private static boolean elementEquals(Object element, Object needle, ObjectMapper objectMapper) {
        if (element == null) {
            return needle == null;
        }
        if (needle == null) {
            return false;
        }
        if (element.equals(needle)) {
            return true;
        }
        // Compare via JsonNode when types differ (e.g. Integer vs Long)
        try {
            return toJsonNode(element, objectMapper).equals(toJsonNode(needle, objectMapper));
        } catch (JacksonException | IllegalArgumentException ex) {
            return String.valueOf(element).equals(String.valueOf(needle));
        }
    }

    private static boolean evalRegex(String body, String path, String patternText) {
        if (patternText == null) {
            return false;
        }
        Object result;
        try {
            result = JsonPath.read(body, path);
        } catch (PathNotFoundException ex) {
            return false;
        }
        if (result == null) {
            return false;
        }
        Pattern pattern = Pattern.compile(patternText);
        return pattern.matcher(String.valueOf(result)).find();
    }

    private static boolean matchesRegex(String text, String regex, Pattern compiledRegex) {
        if (regex == null) {
            return false;
        }
        Pattern pattern = compiledRegex != null ? compiledRegex : Pattern.compile(regex);
        return pattern.matcher(text).matches();
    }

    /**
     * AND-fold multipart field rules (D-09/D-10). Soft-miss when snapshot unavailable,
     * non-multipart, or overflow — never scan decodedText/raw boundary (D-11).
     */
    private static boolean multipartFields(MockConfig.BodyRule rule, BodySnapshot snapshot) {
        List<MockConfig.MultipartFieldRule> fields = rule.multipartFields();
        if (fields == null || fields.isEmpty()) {
            return false;
        }
        if (!multipartPartsAvailable(snapshot)) {
            return false;
        }
        for (MockConfig.MultipartFieldRule field : fields) {
            if (!evalMultipartField(field, snapshot.multipartParts())) {
                return false;
            }
        }
        return true;
    }

    private static boolean multipartPartsAvailable(BodySnapshot snapshot) {
        if (snapshot == null || snapshot.multipartOverflow()) {
            return false;
        }
        if (!isMultipartContentType(snapshot.contentType())) {
            return false;
        }
        return snapshot.multipartParts() != null;
    }

    private static boolean isMultipartContentType(String contentType) {
        return contentType != null
                && contentType.toLowerCase(Locale.ROOT).startsWith("multipart/");
    }

    private static boolean evalMultipartField(
            MockConfig.MultipartFieldRule field, List<BodySnapshot.MultipartPartView> parts) {
        if (field == null || field.op() == null || field.name() == null || field.name().isBlank()) {
            return false;
        }
        BodySnapshot.MultipartPartView part = findFirstPart(parts, field.name());
        return switch (field.op()) {
            case PRESENT -> part != null;
            case EQUALS -> part != null
                    && !part.file()
                    && field.value() != null
                    && field.value().equals(part.textValue());
            case CONTAINS -> part != null
                    && !part.file()
                    && field.value() != null
                    && part.textValue() != null
                    && part.textValue().contains(field.value());
            case FILENAME_EQUALS -> part != null
                    && part.file()
                    && field.value() != null
                    && field.value().equals(part.submittedFilename());
        };
    }

    private static BodySnapshot.MultipartPartView findFirstPart(
            List<BodySnapshot.MultipartPartView> parts, String name) {
        if (parts == null) {
            return null;
        }
        for (BodySnapshot.MultipartPartView part : parts) {
            if (part != null && name.equals(part.name())) {
                return part;
            }
        }
        return null;
    }

    /**
     * Per-failed-field Chinese diagnose for MULTIPART_FIELDS (D-12). Overflow / unavailable
     * emit a single distinct detail instead of field-missing noise (D-13). Never throws.
     */
    private static List<FailedAssertDetail> diagnoseMultipartFields(
            MockConfig.BodyRule rule, BodySnapshot snapshot) {
        if (rule == null || rule.type() != BodyMatchType.MULTIPART_FIELDS) {
            return List.of();
        }
        try {
            if (snapshot != null && snapshot.multipartOverflow()) {
                return List.of(FailedAssertDetail.multipartFieldFailure(
                        null, null, null, null, summarizeMultipartOverflow(snapshot.multipartOverflowReason())));
            }
            if (snapshot == null || !isMultipartContentType(snapshot.contentType())
                    || snapshot.multipartParts() == null) {
                return List.of(FailedAssertDetail.multipartFieldFailure(
                        null, null, null, null, "请求不是 multipart，无法匹配字段规则"));
            }

            List<MockConfig.MultipartFieldRule> fields = rule.multipartFields();
            if (fields == null || fields.isEmpty()) {
                return List.of(FailedAssertDetail.multipartFieldFailure(
                        null, null, null, null, summarizeBodyMiss(rule)));
            }

            List<FailedAssertDetail> failures = new ArrayList<>();
            for (MockConfig.MultipartFieldRule field : fields) {
                if (!evalMultipartField(field, snapshot.multipartParts())) {
                    failures.add(toMultipartDetail(field, snapshot.multipartParts()));
                }
            }
            return List.copyOf(failures);
        } catch (RuntimeException ex) {
            return List.of(FailedAssertDetail.multipartFieldFailure(
                    null, null, null, null, summarizeBodyMiss(rule)));
        }
    }

    private static String summarizeMultipartOverflow(String reason) {
        if (RequestBodyReader.OVERFLOW_PART_COUNT.equals(reason)) {
            return "超过部件数量上限(32)";
        }
        if (RequestBodyReader.OVERFLOW_PART_BYTES.equals(reason)) {
            return "部件内容超过字节上限";
        }
        if (RequestBodyReader.OVERFLOW_TOTAL_BYTES.equals(reason)) {
            return "请求体超过总字节上限";
        }
        if (RequestBodyReader.OVERFLOW_PARSE_FAILURE.equals(reason)) {
            return "multipart 解析失败";
        }
        return "multipart 部件视图不可用";
    }

    private static FailedAssertDetail toMultipartDetail(
            MockConfig.MultipartFieldRule field, List<BodySnapshot.MultipartPartView> parts) {
        String name = field != null && field.name() != null ? field.name() : "";
        String opName = field != null && field.op() != null ? field.op().name() : "";
        String expected = field != null ? field.value() : null;
        BodySnapshot.MultipartPartView part =
                field != null ? findFirstPart(parts, field.name()) : null;

        if (part == null) {
            String expectLabel = expected != null ? expected : (MultipartFieldOp.PRESENT.name().equals(opName) ? "存在" : "");
            String summary = String.format(
                    Locale.ROOT,
                    "字段 %s %s 未命中：期望=%s 实际=«缺失»",
                    name,
                    opName,
                    expectLabel != null ? expectLabel : "");
            return FailedAssertDetail.multipartFieldFailure(name, opName, expected, null, summary);
        }

        if (field.op() == MultipartFieldOp.EQUALS || field.op() == MultipartFieldOp.CONTAINS) {
            if (part.file()) {
                String summary = String.format(
                        Locale.ROOT, "字段 %s %s 需要文本部件，实际为文件", name, opName);
                return FailedAssertDetail.multipartFieldFailure(
                        name, opName, expected, part.submittedFilename(), summary);
            }
        }
        if (field.op() == MultipartFieldOp.FILENAME_EQUALS && !part.file()) {
            String summary = String.format(
                    Locale.ROOT, "字段 %s FILENAME_EQUALS 需要文件部件，实际为文本", name);
            return FailedAssertDetail.multipartFieldFailure(
                    name, opName, expected, part.textValue(), summary);
        }

        String actual = part.file() ? part.submittedFilename() : part.textValue();
        String summary = String.format(
                Locale.ROOT,
                "字段 %s %s 未命中：期望=%s 实际=%s",
                name,
                opName,
                expected != null ? expected : "",
                actual != null ? actual : "«缺失»");
        return FailedAssertDetail.multipartFieldFailure(name, opName, expected, actual, summary);
    }
}

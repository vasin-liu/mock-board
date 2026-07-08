package com.mockboard.engine.script;

import com.mockboard.dispatch.RequestBodyReader.BodySnapshot;
import com.mockboard.engine.matching.MatchContext;
import com.mockboard.engine.matching.MatchRequest;
import com.mockboard.logging.AttributionBuilder;
import com.mockboard.logging.AttributionPayload;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Builds a deep-frozen guest {@code request} object for script execution (D-08–D-14).
 *
 * <p>Host-side JSON parsing for {@code request.body} when Content-Type allows (D-09); always exposes
 * {@code request.bodyRaw}. v2.0 synchronous scripts only — no async (D-07).
 */
public final class ScriptRequestContext {

    private final String preludeScript;

    private ScriptRequestContext(String preludeScript) {
        this.preludeScript = preludeScript;
    }

    public static ScriptRequestContext of(
            MatchRequest request,
            Map<String, String> urlParams,
            MatchContext matchContext,
            boolean bodyTruncated,
            ObjectMapper objectMapper) {
        Map<String, Object> data = buildRequestData(request, urlParams, matchContext, bodyTruncated, objectMapper);
        try {
            String json = objectMapper.writeValueAsString(data);
            return new ScriptRequestContext(buildPrelude(json));
        } catch (JacksonException ex) {
            throw new ScriptRenderException("Failed to build script request context: " + ex.getMessage(), ex);
        }
    }

    /** Guest prelude that materializes and deep-freezes {@code globalThis.request}. */
    public String buildPreludeScript() {
        return preludeScript;
    }

    private static Map<String, Object> buildRequestData(
            MatchRequest request,
            Map<String, String> urlParams,
            MatchContext matchContext,
            boolean bodyTruncated,
            ObjectMapper objectMapper) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("method", request.method() != null ? request.method() : "");
        data.put("path", request.normalizedPath() != null ? request.normalizedPath() : "");
        data.put("query", firstQueryValues(request.queryParams()));
        data.put("headers", normalizedHeaders(request.headers()));
        data.put("bodyTruncated", bodyTruncated);

        if (bodyTruncated) {
            data.put("bodyRaw", "");
            data.put("body", null);
        } else {
            BodySnapshot snapshot = request.bodySnapshot();
            if (snapshot == null) {
                data.put("bodyRaw", "");
                data.put("body", null);
            } else {
                String raw = snapshot.decodedText() != null ? snapshot.decodedText() : "";
                data.put("bodyRaw", raw);
                data.put("body", parseBodyIfJson(snapshot, objectMapper));
            }
        }

        data.put("urlParams", urlParams != null ? Map.copyOf(urlParams) : Map.of());
        data.put("match", buildMatch(matchContext, request));
        return data;
    }

    private static Map<String, String> firstQueryValues(Map<String, List<String>> queryParams) {
        Map<String, String> query = new LinkedHashMap<>();
        if (queryParams == null) {
            return query;
        }
        for (Map.Entry<String, List<String>> entry : queryParams.entrySet()) {
            List<String> values = entry.getValue();
            if (values != null && !values.isEmpty()) {
                query.put(entry.getKey(), values.getFirst());
            }
        }
        return query;
    }

    private static Map<String, String> normalizedHeaders(Map<String, String> headers) {
        Map<String, String> normalized = new LinkedHashMap<>();
        if (headers == null) {
            return normalized;
        }
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null) {
                normalized.put(entry.getKey(), entry.getValue() != null ? entry.getValue() : "");
            }
        }
        return normalized;
    }

    private static JsonNode parseBodyIfJson(BodySnapshot snapshot, ObjectMapper objectMapper) {
        if (snapshot.decodedText() == null || snapshot.decodedText().isBlank()) {
            return null;
        }
        if (!isJsonContentType(snapshot.contentType())) {
            return null;
        }
        try {
            return objectMapper.readTree(snapshot.decodedText());
        } catch (JacksonException ex) {
            return null;
        }
    }

    private static boolean isJsonContentType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return false;
        }
        String lower = contentType.toLowerCase(Locale.ROOT);
        return lower.contains("application/json") || lower.contains("+json");
    }

    private static Map<String, Object> buildMatch(MatchContext matchContext, MatchRequest request) {
        Map<String, Object> match = new LinkedHashMap<>();
        if (matchContext == null) {
            match.put("endpointId", "");
            match.put("branchId", "");
            match.put("endpointVersion", 0);
            match.put("matchedQueryRules", List.of());
            match.put("matchedHeaderRules", List.of());
            match.put("matchedBodyRule", null);
            match.put("defaultBranch", false);
            return match;
        }
        AttributionPayload attribution = AttributionBuilder.build(matchContext, request);
        match.put("endpointId", matchContext.endpoint().endpointId().toString());
        match.put("branchId", matchContext.branch().branchId());
        match.put("endpointVersion", matchContext.endpoint().endpointVersion());
        match.put("matchedQueryRules", attribution.matchedQueryRules());
        match.put("matchedHeaderRules", attribution.matchedHeaderRules());
        match.put("matchedBodyRule", attribution.matchedBodyRule());
        match.put("defaultBranch", attribution.defaultBranch());
        return match;
    }

    private static String buildPrelude(String requestJson) {
        return """
                (function () {
                  const __requestData = %s;
                  const __headers = __requestData.headers;
                  globalThis.request = {
                    method: __requestData.method,
                    path: __requestData.path,
                    query: __requestData.query,
                    headers: __headers,
                    body: __requestData.body,
                    bodyRaw: __requestData.bodyRaw,
                    bodyTruncated: __requestData.bodyTruncated,
                    urlParams: __requestData.urlParams,
                    header: function (name) {
                      if (name == null || String(name).length === 0) {
                        return '';
                      }
                      const lower = String(name).toLowerCase();
                      for (const key of Object.keys(__headers)) {
                        if (key.toLowerCase() === lower) {
                          return __headers[key] ?? '';
                        }
                      }
                      return '';
                    },
                    match: __requestData.match
                  };
                  Object.freeze(request.query);
                  Object.freeze(request.headers);
                  Object.freeze(request.urlParams);
                  if (request.body !== null && typeof request.body === 'object') {
                    Object.freeze(request.body);
                  }
                  Object.freeze(request.match);
                  Object.freeze(request);
                })();
                """
                .formatted(requestJson);
    }
}

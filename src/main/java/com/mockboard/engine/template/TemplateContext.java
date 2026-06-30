package com.mockboard.engine.template;

import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.PathNotFoundException;
import com.mockboard.dispatch.RequestBodyReader.BodySnapshot;
import com.mockboard.engine.matching.MatchRequest;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Handlebars root context — helpers-only access to the inbound request (D-09).
 *
 * <p>For raw JSON field insertion without HTML escaping, use triple-stash {@code {{{body '$.x'}}}}
 * (D-17).
 */
public record TemplateContext(MatchRequest request, Map<String, String> urlParams) {

    public TemplateContext {
        urlParams = urlParams != null ? Map.copyOf(urlParams) : Map.of();
    }

    public static TemplateContext of(MatchRequest request, Map<String, String> urlParams) {
        return new TemplateContext(request, urlParams);
    }

    public String method() {
        return request.method() != null ? request.method() : "";
    }

    public String path() {
        return request.normalizedPath() != null ? request.normalizedPath() : "";
    }

    /** First query value for {@code name}; empty when absent (D-15/D-21). */
    public String queryParamFirst(String name) {
        if (name == null || name.isBlank()) {
            return "";
        }
        List<String> values = request.queryParams().get(name);
        if (values == null || values.isEmpty()) {
            return "";
        }
        return values.getFirst();
    }

    /** Header lookup case-insensitive (D-14/D-21). */
    public String headerIgnoreCase(String name) {
        if (name == null || name.isBlank()) {
            return "";
        }
        String lower = name.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> entry : request.headers().entrySet()) {
            if (entry.getKey() != null && entry.getKey().toLowerCase(Locale.ROOT).equals(lower)) {
                return entry.getValue() != null ? entry.getValue() : "";
            }
        }
        return "";
    }

    /** Path capture by name; empty until Plan 05-04 wires urlParams (D-12). */
    public String urlParam(String name) {
        if (name == null || name.isBlank()) {
            return "";
        }
        String value = urlParams.get(name);
        return value != null ? value : "";
    }

    /**
     * JSONPath extraction from request body; missing path → empty string (D-13/D-20/D-21).
     * Returns string form of scalar values for safe JSON insertion via {@code {{body '$.x'}}}.
     */
    public String bodyJsonPath(String jsonPath) {
        if (jsonPath == null || jsonPath.isBlank()) {
            return "";
        }
        BodySnapshot snapshot = request.bodySnapshot();
        if (snapshot == null || snapshot.decodedText() == null || snapshot.decodedText().isBlank()) {
            return "";
        }
        try {
            Object value = JsonPath.read(snapshot.decodedText(), jsonPath);
            if (value == null) {
                return "";
            }
            return String.valueOf(value);
        } catch (PathNotFoundException ex) {
            return "";
        } catch (Exception ex) {
            return "";
        }
    }
}

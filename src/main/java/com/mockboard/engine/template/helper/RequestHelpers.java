package com.mockboard.engine.template.helper;

import com.github.jknack.handlebars.Helper;
import com.github.jknack.handlebars.Options;
import com.mockboard.engine.template.TemplateContextHolder;

/**
 * Mockoon-style request variable helpers (D-08/D-10). Registered on a helpers-only empty root (D-09).
 */
public final class RequestHelpers {

    private RequestHelpers() {}

    public static Helper<Object> method() {
        return (context, options) -> TemplateContextHolder.require().method();
    }

    public static Helper<Object> path() {
        return (context, options) -> TemplateContextHolder.require().path();
    }

    public static Helper<Object> queryParam() {
        return (context, options) -> {
            String name = hashOrParam(options, "name", 0);
            if (name.isEmpty()) {
                name = literalContext(context);
            }
            return TemplateContextHolder.require().queryParamFirst(name);
        };
    }

    public static Helper<Object> header() {
        return (context, options) -> {
            String name = hashOrParam(options, "name", 0);
            if (name.isEmpty()) {
                name = literalContext(context);
            }
            return TemplateContextHolder.require().headerIgnoreCase(name);
        };
    }

    public static Helper<Object> body() {
        return (context, options) -> {
            String jsonPath = hashOrParam(options, "path", 0);
            if (jsonPath.isEmpty()) {
                jsonPath = hashOrParam(options, "name", 0);
            }
            if (jsonPath.isEmpty()) {
                jsonPath = literalContext(context);
            }
            return TemplateContextHolder.require().bodyJsonPath(jsonPath);
        };
    }

    public static Helper<Object> urlParam() {
        return (context, options) -> {
            String name = hashOrParam(options, "name", 0);
            if (name.isEmpty()) {
                name = literalContext(context);
            }
            return TemplateContextHolder.require().urlParam(name);
        };
    }

    private static String literalContext(Object context) {
        if (context == null) {
            return "";
        }
        String text = context.toString().trim();
        if ((text.startsWith("'") && text.endsWith("'")) || (text.startsWith("\"") && text.endsWith("\""))) {
            return text.substring(1, text.length() - 1);
        }
        return text;
    }

    private static String hashOrParam(Options options, String hashKey, int paramIndex) {
        Object hashValue = options.hash(hashKey);
        if (hashValue != null && !hashValue.toString().isBlank()) {
            return hashValue.toString();
        }
        return paramAt(options, paramIndex);
    }

    private static String paramAt(Options options, int index) {
        if (options.params == null || options.params.length <= index) {
            return "";
        }
        Object raw = options.params[index];
        return raw != null ? raw.toString() : "";
    }
}

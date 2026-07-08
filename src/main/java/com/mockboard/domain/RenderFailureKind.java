package com.mockboard.domain;

import java.util.Locale;

/** Which dynamic response subsystem failed (template Handlebars or GraalJS script). */
public enum RenderFailureKind {
    TEMPLATE,
    SCRIPT;

    public String toApiValue() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static RenderFailureKind fromApiValue(String value) {
        if (value == null) {
            return null;
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "template" -> TEMPLATE;
            case "script" -> SCRIPT;
            default -> throw new IllegalArgumentException("Unknown render failure kind: " + value);
        };
    }
}

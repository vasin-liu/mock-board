package com.mockboard.engine.script;

import java.util.Map;
import java.util.OptionalInt;

/** Normalized script return value before branch-default merge (D-01–D-06). */
public record ScriptResult(
        OptionalInt status, Map<String, String> headers, byte[] bodyBytes, String contentType) {

    public ScriptResult {
        headers = headers != null ? Map.copyOf(headers) : Map.of();
        bodyBytes = bodyBytes != null ? bodyBytes : new byte[0];
    }
}

package com.mockboard.engine.matching;

/**
 * Global fallback response folded into the routing snapshot (D-27/D-28).
 */
public record FallbackConfig(Integer status, String body, String contentType) {

    public boolean configured() {
        return status != null || body != null || contentType != null;
    }
}

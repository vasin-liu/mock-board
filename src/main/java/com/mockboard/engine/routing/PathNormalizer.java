package com.mockboard.engine.routing;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * Normalizes mock endpoint paths for consistent storage and dispatch lookup (D-11).
 *
 * <p>Rules: force a leading {@code /}; strip a trailing {@code /} except for root; preserve case.
 * Null or blank input maps to {@code /}. The same method must be used on both the write side
 * (persist + snapshot key) and the read side (inbound request URI).
 */
public final class PathNormalizer {

    private PathNormalizer() {
    }

    public static String normalize(String raw) {
        String p = (raw == null || raw.isBlank()) ? "/" : raw;
        if (!p.startsWith("/")) {
            p = "/" + p;
        }
        if (p.length() > 1 && p.endsWith("/")) {
            p = p.substring(0, p.length() - 1);
        }
        return p;
    }

    /**
     * Normalizes then URL-decodes percent-encoded segments and collapses duplicate slashes (D-05).
     */
    public static String normalizeDecode(String raw) {
        String p = normalize(raw);
        try {
            p = URLDecoder.decode(p, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ignored) {
            // Malformed %xx sequence — leave path as-is after normalize().
        }
        p = p.replaceAll("//+", "/");
        if (p.length() > 1 && p.endsWith("/")) {
            p = p.substring(0, p.length() - 1);
        }
        return p;
    }
}

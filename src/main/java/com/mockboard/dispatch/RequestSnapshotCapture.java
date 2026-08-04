package com.mockboard.dispatch;

import com.mockboard.dispatch.RequestBodyReader.BodySnapshot;
import com.mockboard.engine.matching.MatchRequest;
import com.mockboard.logging.RequestSnapshotPayload;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure capture/redact/truncate helper for request snapshots (D-02, D-06, D-09, D-10).
 *
 * <p>Input is already-buffered {@link MatchRequest} only — never touches servlet {@code InputStream}.
 * Body field-level redaction is intentionally out of scope (D-10).
 */
public final class RequestSnapshotCapture {

    /** Fixed write-time redact sentinel (D-09). */
    public static final String REDACT_SENTINEL = "[REDACTED]";

    private static final Set<String> FIXED_REDACT_HEADERS = Set.of(
            "authorization",
            "proxy-authorization",
            "cookie",
            "set-cookie");

    private RequestSnapshotCapture() {}

    /**
     * Build a present snapshot from buffered {@link MatchRequest} data.
     *
     * @param matchRequest already-buffered match context (never re-reads servlet stream)
     * @param maxBytes UTF-8 byte ceiling for body text (D-02)
     * @param extraRedactHeaderNames optional extra header names to redact (union with fixed denylist)
     */
    public static RequestSnapshotPayload capture(
            MatchRequest matchRequest, int maxBytes, List<String> extraRedactHeaderNames) {
        Map<String, List<String>> query =
                matchRequest.queryParams() != null ? matchRequest.queryParams() : Map.of();
        Map<String, String> headers = redactHeaders(matchRequest.headers(), extraRedactHeaderNames);

        String bodyText = null;
        boolean truncated = false;
        BodySnapshot body = matchRequest.bodySnapshot();
        if (body != null && body.decodedText() != null) {
            String text = body.decodedText();
            byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
            if (utf8.length > maxBytes) {
                bodyText = truncateUtf8(text, maxBytes);
                truncated = true;
            } else {
                bodyText = text;
            }
        }

        return new RequestSnapshotPayload(query, headers, bodyText, true, truncated);
    }

    static Map<String, String> redactHeaders(
            Map<String, String> headers, List<String> extraRedactHeaderNames) {
        if (headers == null || headers.isEmpty()) {
            return Map.of();
        }
        Set<String> denylist = new HashSet<>(FIXED_REDACT_HEADERS);
        if (extraRedactHeaderNames != null) {
            for (String name : extraRedactHeaderNames) {
                if (name != null && !name.isBlank()) {
                    denylist.add(name.toLowerCase(Locale.ROOT).trim());
                }
            }
        }
        Map<String, String> redacted = new HashMap<>(headers.size());
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            String key = entry.getKey();
            String normalized = key != null ? key.toLowerCase(Locale.ROOT) : "";
            if (denylist.contains(normalized)) {
                redacted.put(key, REDACT_SENTINEL);
            } else {
                redacted.put(key, entry.getValue());
            }
        }
        return redacted;
    }

    /**
     * Truncate {@code text} so UTF-8 encoding length is ≤ {@code maxBytes}, ending on a valid
     * code-point boundary (never mid multibyte sequence).
     */
    static String truncateUtf8(String text, int maxBytes) {
        if (text == null) {
            return null;
        }
        if (maxBytes <= 0) {
            return "";
        }
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length <= maxBytes) {
            return text;
        }
        int len = maxBytes;
        // Back up while inside a multibyte sequence so we never emit a split code point.
        while (len > 0 && (bytes[len] & 0xC0) == 0x80) {
            len--;
        }
        return new String(bytes, 0, len, StandardCharsets.UTF_8);
    }
}

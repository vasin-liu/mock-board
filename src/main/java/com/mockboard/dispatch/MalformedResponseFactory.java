package com.mockboard.dispatch;

import com.mockboard.domain.MockConfig.MalformedPreset;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

/**
 * Pure transformers for FAULT-06 malformed presets (D-09–D-12).
 * Operates on saved raw body text only — never invokes template/script renderers (D-10, D-11).
 */
public final class MalformedResponseFactory {

    /** Fixed Content-Length inflation for {@link MalformedPreset#WRONG_CONTENT_LENGTH}. */
    public static final int WRONG_CONTENT_LENGTH_OFFSET = 17;

    private static final String JSON_CONTENT_TYPE = "application/json";
    private static final byte[] EMPTY_JSON_OBJECT = "{}".getBytes(StandardCharsets.UTF_8);

    private MalformedResponseFactory() {}

    /**
     * @param preset malformed preset (required)
     * @param rawBody saved branch body text; may be null/blank depending on preset rules
     */
    public static MalformedPayload apply(MalformedPreset preset, String rawBody) {
        Objects.requireNonNull(preset, "preset");
        return switch (preset) {
            case TRUNCATED_BODY -> truncatedBody(rawBody);
            case WRONG_CONTENT_LENGTH -> wrongContentLength(rawBody);
            case INVALID_JSON -> invalidJson(rawBody);
        };
    }

    private static MalformedPayload truncatedBody(String rawBody) {
        byte[] source = utf8OrEmptyJson(rawBody);
        int send = Math.max(1, source.length / 2);
        byte[] toWrite = Arrays.copyOf(source, send);
        return new MalformedPayload(toWrite, source.length, 200, JSON_CONTENT_TYPE, true);
    }

    private static MalformedPayload wrongContentLength(String rawBody) {
        byte[] body = utf8Bytes(rawBody == null ? "" : rawBody);
        return new MalformedPayload(
                body, body.length + WRONG_CONTENT_LENGTH_OFFSET, 200, JSON_CONTENT_TYPE, false);
    }

    private static MalformedPayload invalidJson(String rawBody) {
        String corrupted;
        if (rawBody == null || rawBody.isBlank()) {
            corrupted = "!";
        } else {
            corrupted = "!" + rawBody.substring(1);
        }
        byte[] body = corrupted.getBytes(StandardCharsets.UTF_8);
        return new MalformedPayload(body, body.length, 200, JSON_CONTENT_TYPE, false);
    }

    private static byte[] utf8OrEmptyJson(String rawBody) {
        if (rawBody == null || rawBody.isEmpty()) {
            return EMPTY_JSON_OBJECT.clone();
        }
        byte[] bytes = rawBody.getBytes(StandardCharsets.UTF_8);
        return bytes.length == 0 ? EMPTY_JSON_OBJECT.clone() : bytes;
    }

    private static byte[] utf8Bytes(String rawBody) {
        return rawBody.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Bytes ready to write plus declared HTTP metadata for the malformed response.
     *
     * @param bodyBytes bytes to write on the wire (may be truncated vs declared length)
     * @param contentLength value for the Content-Length header
     * @param status HTTP status (always 200 for presets — D-12)
     * @param contentType Content-Type header value
     * @param closeAfterWrite when true, gracefully close the connection after the partial write
     */
    public record MalformedPayload(
            byte[] bodyBytes,
            int contentLength,
            int status,
            String contentType,
            boolean closeAfterWrite) {

        public MalformedPayload {
            bodyBytes = bodyBytes != null ? bodyBytes.clone() : new byte[0];
            contentType = Objects.requireNonNull(contentType, "contentType");
        }

        @Override
        public byte[] bodyBytes() {
            return bodyBytes.clone();
        }
    }
}

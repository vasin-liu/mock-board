package com.mockboard.admin;

import com.mockboard.dispatch.RequestBodyReader.BodySnapshot;
import com.mockboard.dispatch.RequestBodyReader.BodySnapshot.MultipartPartView;
import org.springframework.lang.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Inverse of {@link com.mockboard.dispatch.RequestSnapshotCapture} multipart summary JSON —
 * builds evaluate-equivalent {@link BodySnapshot} for call-log near-miss diagnose (D-08).
 *
 * <p>Detects {@code kind=multipart} <strong>before</strong> the string-body path so summary JSON
 * is never fed to CONTAINS / JSON_ASSERT as whole-body text.
 */
public final class SnapshotBodyReconstructor {

    private final ObjectMapper objectMapper;

    public SnapshotBodyReconstructor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Result of reconstruction: optional body plus honesty flag for multipart-opaque cases
     * (file parts, overflow, valueTruncated, overflowReason, or corrupt multipart-looking JSON).
     */
    public record Result(@Nullable BodySnapshot body, boolean multipartOpaque) {}

    /**
     * Reconstruct a {@link BodySnapshot} from stored log snapshot body text.
     *
     * @param requestBodyText stored {@code request_body_text} (may be null/blank)
     * @param headers snapshot headers (Content-Type lookup is case-insensitive)
     */
    public Result reconstruct(@Nullable String requestBodyText, @Nullable Map<String, String> headers) {
        if (requestBodyText == null || requestBodyText.isBlank()) {
            return new Result(null, false);
        }

        String contentType = contentTypeFrom(headers);
        String trimmed = requestBodyText.trim();

        try {
            JsonNode root = objectMapper.readTree(requestBodyText);
            if (root != null && root.isObject() && "multipart".equals(textOrNull(root, "kind"))) {
                return reconstructMultipart(root, contentType);
            }
        } catch (JacksonException ex) {
            // A5: truncated/corrupt JSON that still looks like multipart summary intent
            if (trimmed.startsWith("{") && trimmed.contains("\"kind\"")) {
                return new Result(null, true);
            }
            // Fall through to string path for non-summary parse failures
        }

        // Non-multipart (or JSON that is not kind=multipart) — never reached for multipart kind
        return new Result(new BodySnapshot(null, requestBodyText, contentType), false);
    }

    private Result reconstructMultipart(JsonNode root, @Nullable String contentType) {
        boolean overflow = root.path("overflow").asBoolean(false);
        String overflowReason = textOrNull(root, "overflowReason");

        List<MultipartPartView> views = new ArrayList<>();
        boolean anyFile = false;
        boolean anyValueTruncated = false;

        JsonNode partsNode = root.path("parts");
        if (partsNode.isArray()) {
            for (JsonNode p : partsNode) {
                boolean file = p.path("file").asBoolean(false);
                boolean valueTruncated = p.path("valueTruncated").asBoolean(false);
                if (file) {
                    anyFile = true;
                }
                if (valueTruncated) {
                    anyValueTruncated = true;
                }
                views.add(
                        new MultipartPartView(
                                textOrNull(p, "name"),
                                file,
                                textOrNull(p, "filename"),
                                file ? null : textOrNull(p, "text"),
                                valueTruncated));
            }
        }

        boolean multipartOpaque =
                overflow || anyFile || anyValueTruncated || overflowReason != null;

        BodySnapshot body =
                new BodySnapshot(
                        null,
                        null,
                        contentType,
                        List.copyOf(views),
                        overflow,
                        overflowReason);
        return new Result(body, multipartOpaque);
    }

    @Nullable
    private static String contentTypeFrom(@Nullable Map<String, String> headers) {
        if (headers == null || headers.isEmpty()) {
            return null;
        }
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null
                    && "content-type".equals(entry.getKey().toLowerCase(Locale.ROOT))) {
                return entry.getValue();
            }
        }
        return null;
    }

    @Nullable
    private static String textOrNull(JsonNode node, String field) {
        JsonNode child = node.get(field);
        if (child == null || child.isNull() || child.isMissingNode()) {
            return null;
        }
        // Capture writes string fields only; missing → null (not empty string).
        if (!child.isString() && !child.isTextual()) {
            return child.isValueNode() ? child.asText() : null;
        }
        return child.asText();
    }
}

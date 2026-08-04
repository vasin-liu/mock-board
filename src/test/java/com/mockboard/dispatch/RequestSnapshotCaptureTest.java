package com.mockboard.dispatch;

import com.mockboard.dispatch.RequestBodyReader.BodySnapshot;
import com.mockboard.engine.matching.MatchRequest;
import com.mockboard.logging.RequestSnapshotPayload;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit gate for {@link RequestSnapshotCapture} redact + UTF-8 truncate (D-02, D-09, D-10, D-16).
 */
class RequestSnapshotCaptureTest {

    /** Fixed write-time redact sentinel (D-09). */
    static final String REDACT_SENTINEL = "[REDACTED]";

    /** Default snapshot body ceiling in bytes (D-02). */
    static final int DEFAULT_MAX_BYTES = 65_536;

    @Test
    void redactsAuthorizationAndCookieHeaderValues() {
        MatchRequest req = new MatchRequest(
                "GET",
                "/snap",
                Map.of(),
                Map.of(
                        "authorization", "Bearer secret-token",
                        "proxy-authorization", "Basic abc",
                        "cookie", "sid=abc",
                        "set-cookie", "sid=abc; Path=/",
                        "x-request-id", "keep-me"),
                null);

        RequestSnapshotPayload snap = RequestSnapshotCapture.capture(req, DEFAULT_MAX_BYTES, List.of());

        assertThat(snap.headers().get("authorization")).isEqualTo(REDACT_SENTINEL);
        assertThat(snap.headers().get("proxy-authorization")).isEqualTo(REDACT_SENTINEL);
        assertThat(snap.headers().get("cookie")).isEqualTo(REDACT_SENTINEL);
        assertThat(snap.headers().get("set-cookie")).isEqualTo(REDACT_SENTINEL);
        assertThat(snap.headers().get("x-request-id")).isEqualTo("keep-me");
        assertThat(snap.present()).isTrue();
    }

    @Test
    void redactsOptionalExtraHeaderNamesFromConfig() {
        MatchRequest req = new MatchRequest(
                "GET",
                "/snap",
                Map.of(),
                Map.of(
                        "x-api-key", "raw-secret",
                        "accept", "application/json"),
                null);

        RequestSnapshotPayload snap =
                RequestSnapshotCapture.capture(req, DEFAULT_MAX_BYTES, List.of("X-Api-Key"));

        assertThat(snap.headers().get("x-api-key")).isEqualTo(REDACT_SENTINEL);
        assertThat(snap.headers().get("accept")).isEqualTo("application/json");
    }

    @Test
    void truncatesBodyByUtf8BytesAndSetsTruncatedTrue() {
        String oversize = "x".repeat(DEFAULT_MAX_BYTES + 100);
        MatchRequest req = new MatchRequest(
                "POST",
                "/snap",
                Map.of(),
                Map.of(),
                new BodySnapshot(oversize.getBytes(StandardCharsets.UTF_8), oversize, "text/plain"));

        RequestSnapshotPayload snap = RequestSnapshotCapture.capture(req, DEFAULT_MAX_BYTES, List.of());

        assertThat(snap.truncated()).isTrue();
        assertThat(snap.bodyText().getBytes(StandardCharsets.UTF_8).length)
                .isLessThanOrEqualTo(DEFAULT_MAX_BYTES);
        assertThat(snap.present()).isTrue();
    }

    @Test
    void truncatesMultibyteUtf8OnValidBoundary() {
        // Each "你" is 3 UTF-8 bytes; maxBytes=5 must stop before splitting a code unit.
        String text = "你好世界";
        MatchRequest req = new MatchRequest(
                "POST",
                "/snap",
                Map.of(),
                Map.of(),
                new BodySnapshot(text.getBytes(StandardCharsets.UTF_8), text, "text/plain; charset=utf-8"));

        RequestSnapshotPayload snap = RequestSnapshotCapture.capture(req, 5, List.of());

        assertThat(snap.truncated()).isTrue();
        byte[] capped = snap.bodyText().getBytes(StandardCharsets.UTF_8);
        assertThat(capped.length).isLessThanOrEqualTo(5);
        assertThat(new String(capped, StandardCharsets.UTF_8)).isEqualTo("你");
    }

    @Test
    void underCapBodyReturnsFullTextWithTruncatedFalse() {
        String body = "{\"ok\":true}";
        MatchRequest req = new MatchRequest(
                "POST",
                "/snap",
                Map.of(),
                Map.of(),
                new BodySnapshot(body.getBytes(StandardCharsets.UTF_8), body, "application/json"));

        RequestSnapshotPayload snap = RequestSnapshotCapture.capture(req, DEFAULT_MAX_BYTES, List.of());

        assertThat(snap.truncated()).isFalse();
        assertThat(snap.bodyText()).isEqualTo(body);
        assertThat(snap.present()).isTrue();
    }

    @Test
    void nullBodySnapshotLeavesBodyTextAbsent() {
        MatchRequest req = new MatchRequest(
                "GET",
                "/snap",
                Map.of("q", List.of("1")),
                Map.of("accept", "application/json"),
                null);

        RequestSnapshotPayload snap = RequestSnapshotCapture.capture(req, DEFAULT_MAX_BYTES, List.of());

        assertThat(snap.bodyText()).isNull();
        assertThat(snap.truncated()).isFalse();
        assertThat(snap.present()).isTrue();
        assertThat(snap.query().get("q")).containsExactly("1");
        assertThat(snap.headers().get("accept")).isEqualTo("application/json");
    }
}

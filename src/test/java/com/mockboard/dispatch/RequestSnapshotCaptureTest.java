package com.mockboard.dispatch;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit scaffold for {@code RequestSnapshotCapture} (D-02, D-09, D-16).
 *
 * <p>Wave 0: class stays {@link Disabled} until plan 20-02 removes the annotation and wires
 * calls to the real helper. Assertions below document the locked contract so 20-02 only
 * enables + implements.
 */
@Disabled("Phase 20 Wave 1 — enable when RequestSnapshotCapture lands")
class RequestSnapshotCaptureTest {

    /** Fixed write-time redact sentinel (D-09). */
    static final String REDACT_SENTINEL = "[REDACTED]";

    /** Default snapshot body ceiling in bytes (D-02). */
    static final int DEFAULT_MAX_BYTES = 65_536;

    @Test
    void redactsAuthorizationAndCookieHeaderValues() {
        // 20-02 replace with:
        // MatchRequest req = new MatchRequest("GET", "/snap", Map.of(), Map.of(
        //         "authorization", "Bearer secret-token",
        //         "proxy-authorization", "Basic abc",
        //         "cookie", "sid=abc",
        //         "set-cookie", "sid=abc; Path=/",
        //         "x-request-id", "keep-me"), null);
        // RequestSnapshotPayload snap = RequestSnapshotCapture.capture(req, DEFAULT_MAX_BYTES, List.of());
        // assertThat(snap.headers().get("authorization")).isEqualTo(REDACT_SENTINEL);
        // assertThat(snap.headers().get("proxy-authorization")).isEqualTo(REDACT_SENTINEL);
        // assertThat(snap.headers().get("cookie")).isEqualTo(REDACT_SENTINEL);
        // assertThat(snap.headers().get("set-cookie")).isEqualTo(REDACT_SENTINEL);
        // assertThat(snap.headers().get("x-request-id")).isEqualTo("keep-me");

        Map<String, String> expectedAfterRedact = Map.of(
                "authorization", REDACT_SENTINEL,
                "proxy-authorization", REDACT_SENTINEL,
                "cookie", REDACT_SENTINEL,
                "set-cookie", REDACT_SENTINEL,
                "x-request-id", "keep-me");
        assertThat(expectedAfterRedact.get("authorization")).isEqualTo(REDACT_SENTINEL);
        assertThat(expectedAfterRedact.get("cookie")).isEqualTo(REDACT_SENTINEL);
        assertThat(expectedAfterRedact.get("x-request-id")).isEqualTo("keep-me");
        assertThat(List.of("authorization", "proxy-authorization", "cookie", "set-cookie"))
                .as("D-09 minimum denylist (case-insensitive names)")
                .hasSize(4);
    }

    @Test
    void truncatesBodyByUtf8BytesAndSetsTruncatedTrue() {
        // 20-02 replace with:
        // String oversize = "x".repeat(DEFAULT_MAX_BYTES + 100);
        // MatchRequest req = new MatchRequest("POST", "/snap", Map.of(), Map.of(),
        //         new RequestBodyReader.BodySnapshot(oversize.getBytes(UTF_8), oversize, "text/plain"));
        // RequestSnapshotPayload snap = RequestSnapshotCapture.capture(req, DEFAULT_MAX_BYTES, List.of());
        // assertThat(snap.truncated()).isTrue();
        // assertThat(snap.bodyText().getBytes(UTF_8).length).isLessThanOrEqualTo(DEFAULT_MAX_BYTES);
        // assertThat(snap.present()).isTrue();

        String oversize = "x".repeat(DEFAULT_MAX_BYTES + 100);
        assertThat(oversize.getBytes(StandardCharsets.UTF_8).length).isGreaterThan(DEFAULT_MAX_BYTES);
        // Contract: truncated body UTF-8 length ≤ maxBytes; truncated flag true (D-02).
        int cappedLength = Math.min(oversize.getBytes(StandardCharsets.UTF_8).length, DEFAULT_MAX_BYTES);
        assertThat(cappedLength).isLessThanOrEqualTo(DEFAULT_MAX_BYTES);
        assertThat(true).as("requestSnapshotTruncated expected true when cut").isTrue();
    }

    @Test
    void nullBodySnapshotLeavesBodyTextAbsent() {
        // 20-02 replace with:
        // MatchRequest req = new MatchRequest("GET", "/snap", Map.of("q", List.of("1")),
        //         Map.of("accept", "application/json"), null);
        // RequestSnapshotPayload snap = RequestSnapshotCapture.capture(req, DEFAULT_MAX_BYTES, List.of());
        // assertThat(snap.bodyText()).isNull();
        // assertThat(snap.truncated()).isFalse();
        // assertThat(snap.present()).isTrue();

        String bodyText = null;
        boolean truncated = false;
        assertThat(bodyText).as("null BodySnapshot → absent body text").isNull();
        assertThat(truncated).as("no snapshot truncate when body absent").isFalse();
    }
}

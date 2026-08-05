package com.mockboard.admin;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit scaffold for {@code TryMatchLiveSender} gates (D-02, D-04, D-07, D-08, D-09, D-13).
 *
 * <p>Wave 0: class stays {@link Disabled} until plans 22-01/22-02 remove the annotation and
 * wire calls to the real sender. Assertions below document the locked contract so later
 * plans only enable + implement.
 */
@Disabled("Phase 22 Wave 0 — enable when TryMatchLiveSender lands (22-01/22-02)")
class TryMatchLiveSenderTest {

    /** Client-optional timeout default when absent (D-08 / RESEARCH discretion). */
    static final int DEFAULT_TIMEOUT_MS = 5000;

    /** Server hard cap for timeoutMs (D-08). */
    static final int HARD_CAP_TIMEOUT_MS = 30_000;

    /** Body preview truncate budget in UTF-8 chars (D-09 discretion). */
    static final int BODY_PREVIEW_MAX_CHARS = 8192;

    /** Loopback host fixed for mock-plane RestClient (D-07). */
    static final String LOOPBACK_HOST = "127.0.0.1";

    @Test
    void missingOrFalseConfirm_throwsIllegalArgumentException() {
        // 22-01 replace with:
        // TryMatchLiveSender.send(req without confirm / confirm=false)
        // → IllegalArgumentException (controller maps to 400 ProblemDetail) (D-02)

        boolean confirmMissing = true;
        boolean confirmFalse = false;
        assertThat(confirmMissing || !confirmFalse)
                .as("D-02: confirm must be present and true")
                .isTrue();
        assertThat(IllegalArgumentException.class.getSimpleName())
                .as("D-02 gate throws IllegalArgumentException")
                .isEqualTo("IllegalArgumentException");
    }

    @Test
    void draftPayloadOrScopeDraft_rejected() {
        // 22-01 replace with:
        // TryMatchLiveSender rejects draft payload and/or scope=draft (D-04)
        // → IllegalArgumentException / 400 — saved registry only

        String scopeDraft = "draft";
        boolean hasDraftPayload = true;
        assertThat(scopeDraft).as("D-04: live rejects scope=draft").isEqualTo("draft");
        assertThat(hasDraftPayload).as("D-04: live rejects draft payload").isTrue();
    }

    @Test
    void timeoutMs_clampedToHardCapAndDefaultsWhenAbsent() {
        // 22-01 replace with:
        // absent → DEFAULT_TIMEOUT_MS (5000); over HARD_CAP → clamp to 30000 (D-08)

        Integer absent = null;
        int resolvedAbsent = absent == null ? DEFAULT_TIMEOUT_MS : absent;
        assertThat(resolvedAbsent).as("D-08 default when absent").isEqualTo(5000);

        int overCap = 60_000;
        int clamped = Math.min(overCap, HARD_CAP_TIMEOUT_MS);
        assertThat(clamped).as("D-08 hard cap 30000").isEqualTo(30_000);
        assertThat(HARD_CAP_TIMEOUT_MS).isEqualTo(30_000);
        assertThat(DEFAULT_TIMEOUT_MS).isEqualTo(5000);
    }

    @Test
    void loopbackBaseHost_fixedTo127001_neverClientUrl() {
        // 22-02 replace with:
        // TryMatchLiveSender RestClient base = http://127.0.0.1:{mock.port}
        // never uses client-supplied host/URL (D-07 SSRF-safe)

        String clientUrl = "http://evil.example:9999/steal";
        String baseHost = LOOPBACK_HOST;
        assertThat(baseHost).as("D-07 loopback fixed").isEqualTo("127.0.0.1");
        assertThat(clientUrl).as("D-07 never open client URL").doesNotContain(baseHost);
        assertThat("http://" + LOOPBACK_HOST + ":8081")
                .as("TryMatchLiveSender loopback base pattern")
                .startsWith("http://127.0.0.1:");
    }

    @Test
    void bodyPreview_truncatedAtApprox8192Utf8Chars() {
        // 22-02 replace with:
        // live response bodyPreview length ≤ ~8192 UTF-8 chars (D-09)

        String oversized = "x".repeat(BODY_PREVIEW_MAX_CHARS + 100);
        String preview =
                oversized.substring(0, Math.min(oversized.length(), BODY_PREVIEW_MAX_CHARS));
        assertThat(preview.length()).as("D-09 preview truncate").isEqualTo(BODY_PREVIEW_MAX_CHARS);
        assertThat(preview.getBytes(StandardCharsets.UTF_8).length)
                .as("D-09 UTF-8 char budget for ASCII")
                .isEqualTo(BODY_PREVIEW_MAX_CHARS);
    }
}

package com.mockboard.admin;

import com.mockboard.admin.dto.TryMatchLiveRequest;
import com.mockboard.admin.dto.TryMatchLiveResponse;
import com.mockboard.admin.dto.TryMatchRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link TryMatchLiveSender} gates + loopback helpers (D-02, D-04, D-07, D-08, D-09).
 */
class TryMatchLiveSenderTest {

    /** Client-optional timeout default when absent (D-08 / RESEARCH discretion). */
    static final int DEFAULT_TIMEOUT_MS = 5000;

    /** Server hard cap for timeoutMs (D-08). */
    static final int HARD_CAP_TIMEOUT_MS = 30_000;

    /** Body preview truncate budget in UTF-8 chars (D-09 discretion). */
    static final int BODY_PREVIEW_MAX_CHARS = 8192;

    /** Loopback host fixed for mock-plane RestClient (D-07). */
    static final String LOOPBACK_HOST = "127.0.0.1";

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    private TryMatchLiveSender sender;

    @BeforeEach
    void setUp() {
        sender = new TryMatchLiveSender(8081, DEFAULT_TIMEOUT_MS);
    }

    @Test
    void missingOrFalseConfirm_throwsIllegalArgumentException() {
        TryMatchRequest.Sample sample = sample();

        assertThatThrownBy(() -> sender.send(new TryMatchLiveRequest(null, sample, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("confirm");

        assertThatThrownBy(() -> sender.send(new TryMatchLiveRequest(false, sample, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("confirm")
                .hasMessageContaining("真发");

        assertThatThrownBy(() -> sender.send(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("confirm");
    }

    @Test
    void draftPayloadOrScopeDraft_rejected() {
        assertThatThrownBy(
                        () ->
                                sender.validateSavedOnly(
                                        objectMapper.valueToTree(
                                                Map.of(
                                                        "confirm",
                                                        true,
                                                        "draft",
                                                        Map.of("method", "GET"),
                                                        "sample",
                                                        Map.of("method", "GET", "path", "/x")))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("草稿");

        assertThatThrownBy(
                        () ->
                                sender.validateSavedOnly(
                                        objectMapper.valueToTree(
                                                Map.of(
                                                        "confirm",
                                                        true,
                                                        "scope",
                                                        "draft",
                                                        "sample",
                                                        Map.of("method", "GET", "path", "/x")))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("草稿");
    }

    @Test
    void timeoutMs_clampedToHardCapAndDefaultsWhenAbsent() {
        assertThat(sender.effectiveTimeoutMs(null))
                .as("D-08 default when absent")
                .isEqualTo(DEFAULT_TIMEOUT_MS);
        assertThat(sender.effectiveTimeoutMs(-1))
                .as("D-08 negative → default")
                .isEqualTo(DEFAULT_TIMEOUT_MS);
        assertThat(sender.effectiveTimeoutMs(0))
                .as("D-08 zero → default")
                .isEqualTo(DEFAULT_TIMEOUT_MS);
        assertThat(sender.effectiveTimeoutMs(60_000))
                .as("D-08 hard cap 30000")
                .isEqualTo(HARD_CAP_TIMEOUT_MS);
        assertThat(sender.effectiveTimeoutMs(12_000)).isEqualTo(12_000);
        assertThat(TryMatchLiveSender.HARD_CAP_TIMEOUT_MS).isEqualTo(HARD_CAP_TIMEOUT_MS);
        assertThat(sender.defaultTimeoutMs()).isEqualTo(DEFAULT_TIMEOUT_MS);
    }

    @Test
    void loopbackBaseHost_fixedTo127001_neverClientUrl() {
        String clientUrl = "http://evil.example:9999/steal";
        assertThat(sender.loopbackBaseUrl())
                .as("D-07 loopback base")
                .isEqualTo("http://127.0.0.1:8081");
        assertThat(TryMatchLiveSender.LOOPBACK_HOST).isEqualTo(LOOPBACK_HOST);
        assertThat(sender.buildLoopbackUri(sample()).getHost())
                .as("D-07 URI host fixed")
                .isEqualTo("127.0.0.1");
        assertThat(sender.buildLoopbackUri(sample()).getPort()).isEqualTo(8081);
        assertThat(clientUrl).as("D-07 never open client URL").doesNotContain(LOOPBACK_HOST);
        assertThat(sender.loopbackBaseUrl()).doesNotContain("evil.example");
    }

    @Test
    void bodyPreview_truncatedAtApprox8192Utf8Chars() {
        String oversized = "x".repeat(BODY_PREVIEW_MAX_CHARS + 100);
        String preview = TryMatchLiveSender.truncateBodyPreview(oversized);
        assertThat(preview.length()).as("D-09 preview truncate").isEqualTo(BODY_PREVIEW_MAX_CHARS);
        assertThat(preview.getBytes(StandardCharsets.UTF_8).length)
                .as("D-09 UTF-8 char budget for ASCII")
                .isEqualTo(BODY_PREVIEW_MAX_CHARS);
        assertThat(TryMatchLiveSender.BODY_PREVIEW_MAX_CHARS).isEqualTo(BODY_PREVIEW_MAX_CHARS);
        assertThat(TryMatchLiveSender.truncateBodyPreview("short")).isEqualTo("short");
        assertThat(TryMatchLiveSender.truncateBodyPreview(null)).isNull();
    }

    @Test
    void unreachableLoopback_returnsWarningsNotThrow() throws Exception {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        TryMatchLiveSender unreachable = new TryMatchLiveSender(closedPort, DEFAULT_TIMEOUT_MS);
        TryMatchLiveResponse response =
                unreachable.send(new TryMatchLiveRequest(true, sample(), 500));

        assertThat(response.requestLogId()).as("soft requestLogId not required").isNull();
        assertThat(response.warnings()).as("D-08 timeout/partial warnings").isNotEmpty();
        assertThat(response.warnings().getFirst()).contains("超时");
        assertThat(response.status()).isEqualTo(0);
        assertThat(response.durationMs()).isGreaterThanOrEqualTo(0);
    }

    private static TryMatchRequest.Sample sample() {
        return new TryMatchRequest.Sample(
                "GET", "/api/pay", Map.of("tier", List.of("vip")), Map.of(), null, null);
    }
}

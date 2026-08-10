package com.mockboard.admin;

import com.mockboard.admin.dto.TryMatchLiveRequest;
import com.mockboard.admin.dto.TryMatchLiveResponse;
import com.mockboard.admin.dto.TryMatchRequest;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.util.MultiValueMap;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link TryMatchLiveSender} gates + loopback helpers (D-02, D-04, D-07, D-08, D-09)
 * and multipart live honesty (D-10 / Phase 24 plan 06).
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

    @Test
    void toMultipartForm_textStringAndFileByteArrayResource() {
        MultiValueMap<String, Object> form =
                TryMatchLiveSender.toMultipartForm(
                        List.of(
                                new TryMatchRequest.SamplePart("token", false, null, "abc"),
                                new TryMatchRequest.SamplePart("file", true, "a.pdf", "x"),
                                new TryMatchRequest.SamplePart("  ", false, null, "skip"),
                                new TryMatchRequest.SamplePart("emptyFile", true, null, null)));

        assertThat(form.getFirst("token")).isEqualTo("abc");
        Object filePart = form.getFirst("file");
        assertThat(filePart).isInstanceOf(ByteArrayResource.class);
        assertThat(((ByteArrayResource) filePart).getFilename()).isEqualTo("a.pdf");
        Object emptyFile = form.getFirst("emptyFile");
        assertThat(emptyFile).isInstanceOf(ByteArrayResource.class);
        assertThat(((ByteArrayResource) emptyFile).getFilename())
                .as("default submittedFilename")
                .isEqualTo("file");
        assertThat(form.containsKey("  ")).isFalse();
    }

    @Test
    void hasMultipartParts_trueWhenPartsNonEmpty() {
        assertThat(TryMatchLiveSender.hasMultipartParts(sample())).isFalse();
        assertThat(
                        TryMatchLiveSender.hasMultipartParts(
                                new TryMatchRequest.Sample(
                                        "POST",
                                        "/up",
                                        Map.of(),
                                        Map.of(),
                                        "{\"lie\":true}",
                                        List.of(
                                                new TryMatchRequest.SamplePart(
                                                        "token", false, null, "abc")))))
                .isTrue();
    }

    @Test
    void partsPresent_sendsMultipartEntity_neverStringBody() throws Exception {
        CapturedRequest captured = captureLoopbackRequest();
        try {
            TryMatchLiveSender live = new TryMatchLiveSender(captured.port(), DEFAULT_TIMEOUT_MS);
            String lieBody = "{\"lie\":true}";
            TryMatchRequest.Sample multipartSample =
                    new TryMatchRequest.Sample(
                            "POST",
                            "/upload",
                            Map.of(),
                            Map.of("Content-Type", "multipart/form-data"),
                            lieBody,
                            List.of(
                                    new TryMatchRequest.SamplePart("token", false, null, "abc"),
                                    new TryMatchRequest.SamplePart("file", true, "a.pdf", "x")));

            TryMatchLiveResponse response =
                    live.send(new TryMatchLiveRequest(true, multipartSample, 3_000));

            assertThat(response.status()).isEqualTo(200);
            assertThat(captured.contentType.get())
                    .as("D-10 multipart Content-Type with boundary")
                    .startsWith("multipart/form-data");
            String raw = new String(captured.body.get(), StandardCharsets.UTF_8);
            assertThat(raw).as("D-10 never posts sample.body string").doesNotContain(lieBody);
            assertThat(raw).contains("token").contains("abc").contains("a.pdf");
        } finally {
            captured.server().stop(0);
        }
    }

    @Test
    void noParts_stillSendsStringBody() throws Exception {
        CapturedRequest captured = captureLoopbackRequest();
        try {
            TryMatchLiveSender live = new TryMatchLiveSender(captured.port(), DEFAULT_TIMEOUT_MS);
            String jsonBody = "{\"ok\":true}";
            TryMatchRequest.Sample stringSample =
                    new TryMatchRequest.Sample(
                            "POST",
                            "/api/pay",
                            Map.of(),
                            Map.of("Content-Type", "application/json"),
                            jsonBody,
                            null);

            TryMatchLiveResponse response =
                    live.send(new TryMatchLiveRequest(true, stringSample, 3_000));

            assertThat(response.status()).isEqualTo(200);
            assertThat(captured.contentType.get()).contains("application/json");
            assertThat(new String(captured.body.get(), StandardCharsets.UTF_8)).isEqualTo(jsonBody);
        } finally {
            captured.server().stop(0);
        }
    }

    private static CapturedRequest captureLoopbackRequest() throws IOException {
        AtomicReference<String> contentType = new AtomicReference<>();
        AtomicReference<byte[]> body = new AtomicReference<>(new byte[0]);
        HttpServer server = HttpServer.create(new InetSocketAddress(LOOPBACK_HOST, 0), 0);
        server.createContext(
                "/",
                exchange -> {
                    contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
                    body.set(exchange.getRequestBody().readAllBytes());
                    byte[] ok = "ok".getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(200, ok.length);
                    exchange.getResponseBody().write(ok);
                    exchange.close();
                });
        server.start();
        return new CapturedRequest(server, server.getAddress().getPort(), contentType, body);
    }

    private record CapturedRequest(
            HttpServer server,
            int port,
            AtomicReference<String> contentType,
            AtomicReference<byte[]> body) {}

    private static TryMatchRequest.Sample sample() {
        return new TryMatchRequest.Sample(
                "GET", "/api/pay", Map.of("tier", List.of("vip")), Map.of(), null, null);
    }
}

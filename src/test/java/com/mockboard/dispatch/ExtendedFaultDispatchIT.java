package com.mockboard.dispatch;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.MockEndpointResponse;
import com.mockboard.admin.dto.UpdateMockEndpointRequest;
import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatusCode;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * FAULT-04/05/06/07 — extended fault dispatch on DelayScheduler async spine, including D-08
 * close-vs-RST distinction.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ExtendedFaultDispatchIT {

    private static int mockPort;

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }

    @Value("${local.server.port}")
    int serverPort;

    private RestClient adminClient() {
        return RestClient.create("http://localhost:" + serverPort);
    }

    private RestClient mockClient() {
        return RestClient.create("http://localhost:" + mockPort);
    }

    @Test
    void timeoutGateway() {
        String path = "/fault-gateway-" + UUID.randomUUID();
        int delayMs = 400;
        MockConfig.ResponseBranch branch =
                faultBranch(
                        delayMs,
                        "ignored-body",
                        MockConfig.FaultMode.TIMEOUT,
                        MockConfig.TimeoutStyle.GATEWAY,
                        null,
                        null);
        postEndpoint("GET", path, List.of(branch));

        long start = System.nanoTime();
        Hit hit =
                mockClient()
                        .get()
                        .uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);

        assertThat(elapsedMs).isGreaterThanOrEqualTo(delayMs - 150);
        assertThat(hit.status().value()).isEqualTo(504);
        assertThat(hit.body()).contains("\"error\":\"gateway timeout\"");
    }

    @Test
    void connectionReset() {
        String path = "/fault-rst-" + UUID.randomUUID();
        MockConfig.ResponseBranch branch =
                faultBranch(
                        null,
                        "ignored",
                        MockConfig.FaultMode.CONNECTION_RESET,
                        null,
                        null,
                        null);
        postEndpoint("GET", path, List.of(branch));

        assertThatThrownBy(() -> rawHttpGet(path, 5_000))
                .isInstanceOf(IOException.class)
                .satisfies(
                        ex ->
                                assertThat(ex.getMessage().toLowerCase(Locale.ROOT))
                                        .contains("connection reset"));
    }

    @Test
    void timeoutCloseDistinctFromRst() throws Exception {
        String path = "/fault-close-" + UUID.randomUUID();
        int delayMs = 350;
        MockConfig.ResponseBranch branch =
                faultBranch(
                        delayMs,
                        "ignored",
                        MockConfig.FaultMode.TIMEOUT,
                        MockConfig.TimeoutStyle.CLOSE,
                        null,
                        null);
        postEndpoint("GET", path, List.of(branch));

        long start = System.nanoTime();
        RawRead closeRead = rawHttpGet(path, 8_000);
        long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);

        assertThat(elapsedMs).isGreaterThanOrEqualTo(delayMs - 150);
        assertThat(closeRead.eof()).isTrue();
        assertThat(closeRead.bytes().length).isLessThan(16);
        assertThat(closeRead.errorMessage() == null ? "" : closeRead.errorMessage().toLowerCase(Locale.ROOT))
                .doesNotContain("connection reset");
    }

    @Test
    void malformedInvalidJsonSkipsTemplateRender() {
        String path = "/fault-malformed-" + UUID.randomUUID();
        String rawBody = "{\"ok\":true,\"x\":\"{{faker 'name.badMethod'}}\"}";
        MockConfig.ResponseBranch branch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        null,
                        true,
                        null,
                        null,
                        null,
                        500,
                        "text/plain",
                        null,
                        MockConfig.BodyMode.TEMPLATE,
                        rawBody,
                        null,
                        MockConfig.FaultMode.MALFORMED,
                        null,
                        MockConfig.MalformedPreset.INVALID_JSON);
        postEndpoint("GET", path, List.of(branch));

        Hit hit =
                mockClient()
                        .get()
                        .uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("!" + rawBody.substring(1));
        assertThat(hit.body()).doesNotContain("template render failed");
    }

    /** D-18 / LIVE-01 — PUT faultMode takes effect on next mock-plane call without restart. */
    @Test
    void liveReloadFaultMode() {
        String path = "/fault-live-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        MockConfig.ResponseBranch normal =
                new MockConfig.ResponseBranch(
                        branchId,
                        null,
                        true,
                        null,
                        true,
                        null,
                        null,
                        null,
                        200,
                        "text/plain",
                        null,
                        null,
                        "ok",
                        null,
                        null,
                        null,
                        null);
        MockEndpointCreateResponse created = postEndpointReturning("GET", path, List.of(normal));

        Hit before =
                mockClient()
                        .get()
                        .uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(before.status().value()).isEqualTo(200);
        assertThat(before.body()).isEqualTo("ok");

        int delayMs = 200;
        MockConfig updatedConfig =
                new MockConfig(
                        null,
                        List.of(
                                faultBranch(
                                        delayMs,
                                        "ignored",
                                        MockConfig.FaultMode.TIMEOUT,
                                        MockConfig.TimeoutStyle.GATEWAY,
                                        null,
                                        null,
                                        branchId)),
                        null,
                        null,
                        null,
                        null,
                        null);
        UpdateMockEndpointRequest update =
                new UpdateMockEndpointRequest(
                        "GET",
                        path,
                        updatedConfig,
                        5,
                        true,
                        created.endpoint().version());
        adminClient()
                .put()
                .uri("/api/endpoints/" + created.endpoint().id())
                .body(update)
                .retrieve()
                .body(MockEndpointResponse.class);

        Hit after =
                mockClient()
                        .get()
                        .uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(after.status().value()).isEqualTo(504);
        assertThat(after.body()).contains("\"error\":\"gateway timeout\"");
    }

    @Test
    void malformedWrongContentLengthHeaderVsBody() throws Exception {
        String path = "/fault-wrong-cl-" + UUID.randomUUID();
        String rawBody = "{\"hello\":\"world\"}";
        byte[] expectedBody = rawBody.getBytes(StandardCharsets.UTF_8);
        MockConfig.ResponseBranch branch =
                faultBranch(
                        null,
                        rawBody,
                        MockConfig.FaultMode.MALFORMED,
                        null,
                        MockConfig.MalformedPreset.WRONG_CONTENT_LENGTH,
                        null);
        postEndpoint("GET", path, List.of(branch));

        RawHttpResponse raw = rawHttpGetFull(path, 3_000);
        assertThat(raw.status()).isEqualTo(200);
        assertThat(raw.contentLength())
                .isEqualTo(expectedBody.length + MalformedResponseFactory.WRONG_CONTENT_LENGTH_OFFSET);
        assertThat(raw.body()).isEqualTo(expectedBody);
    }

    private static MockConfig.ResponseBranch faultBranch(
            Integer delayMs,
            String body,
            MockConfig.FaultMode faultMode,
            MockConfig.TimeoutStyle timeoutStyle,
            MockConfig.MalformedPreset malformedPreset,
            MockConfig.BodyMode bodyMode) {
        return faultBranch(
                delayMs, body, faultMode, timeoutStyle, malformedPreset, bodyMode, UUID.randomUUID().toString());
    }

    private static MockConfig.ResponseBranch faultBranch(
            Integer delayMs,
            String body,
            MockConfig.FaultMode faultMode,
            MockConfig.TimeoutStyle timeoutStyle,
            MockConfig.MalformedPreset malformedPreset,
            MockConfig.BodyMode bodyMode,
            String branchId) {
        return new MockConfig.ResponseBranch(
                branchId,
                null,
                true,
                null,
                true,
                null,
                null,
                null,
                200,
                "application/json",
                null,
                bodyMode,
                body,
                delayMs,
                faultMode,
                timeoutStyle,
                malformedPreset);
    }

    private void postEndpoint(String method, String path, List<MockConfig.ResponseBranch> branches) {
        postEndpointReturning(method, path, branches);
    }

    private MockEndpointCreateResponse postEndpointReturning(
            String method, String path, List<MockConfig.ResponseBranch> branches) {
        MockConfig config = new MockConfig(null, branches, null, null, null, null, null);
        CreateMockEndpointRequest request = new CreateMockEndpointRequest(method, path, config, 5, true);
        MockEndpointCreateResponse created =
                adminClient()
                        .post()
                        .uri("/api/endpoints")
                        .body(request)
                        .retrieve()
                        .body(MockEndpointCreateResponse.class);
        assertThat(created).isNotNull();
        assertThat(created.endpoint()).isNotNull();
        return created;
    }

    /**
     * Raw GET over a socket. Returns EOF-style read for graceful close; throws on connection reset.
     */
    private static RawRead rawHttpGet(String path, int soTimeoutMs) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("localhost", mockPort), 3_000);
            socket.setSoTimeout(soTimeoutMs);
            OutputStream out = socket.getOutputStream();
            String request =
                    "GET "
                            + path
                            + " HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n";
            out.write(request.getBytes(StandardCharsets.UTF_8));
            out.flush();
            try {
                byte[] bytes = readAvailable(socket.getInputStream());
                return new RawRead(bytes, true, null);
            } catch (IOException ex) {
                String msg = ex.getMessage() != null ? ex.getMessage() : "";
                if (msg.toLowerCase(Locale.ROOT).contains("connection reset")) {
                    throw ex;
                }
                return new RawRead(new byte[0], true, msg);
            }
        }
    }

    private static RawHttpResponse rawHttpGetFull(String path, int soTimeoutMs) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("localhost", mockPort), 3_000);
            socket.setSoTimeout(soTimeoutMs);
            OutputStream out = socket.getOutputStream();
            String request =
                    "GET "
                            + path
                            + " HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n";
            out.write(request.getBytes(StandardCharsets.UTF_8));
            out.flush();

            byte[] raw = readAvailableBounded(socket.getInputStream(), soTimeoutMs);
            String text = new String(raw, StandardCharsets.UTF_8);
            int headerEnd = text.indexOf("\r\n\r\n");
            assertThat(headerEnd).isGreaterThan(0);
            String headerBlock = text.substring(0, headerEnd);
            byte[] body = java.util.Arrays.copyOfRange(raw, headerEnd + 4, raw.length);

            String[] statusLine = headerBlock.split("\r\n", 2)[0].split(" ");
            int status = Integer.parseInt(statusLine[1]);
            int contentLength = -1;
            for (String line : headerBlock.split("\r\n")) {
                if (line.toLowerCase(Locale.ROOT).startsWith("content-length:")) {
                    contentLength = Integer.parseInt(line.substring(line.indexOf(':') + 1).trim());
                }
            }
            return new RawHttpResponse(status, contentLength, body);
        }
    }

    private static byte[] readAvailable(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[512];
        int n;
        while ((n = in.read(chunk)) != -1) {
            buf.write(chunk, 0, n);
        }
        return buf.toByteArray();
    }

    /** Reads until EOF or socket timeout; does not require hang for wrong CL (Pitfall 6). */
    private static byte[] readAvailableBounded(InputStream in, int soTimeoutMs) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[512];
        try {
            int n;
            while ((n = in.read(chunk)) != -1) {
                buf.write(chunk, 0, n);
            }
        } catch (java.net.SocketTimeoutException ignored) {
            // expected when Content-Length claims more bytes than sent
        }
        return buf.toByteArray();
    }

    private record Hit(HttpStatusCode status, String body) {}

    private record RawRead(byte[] bytes, boolean eof, String errorMessage) {}

    private record RawHttpResponse(int status, int contentLength, byte[] body) {}

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

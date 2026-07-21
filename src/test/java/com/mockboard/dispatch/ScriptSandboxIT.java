package com.mockboard.dispatch;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatusCode;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * DYN-04/DYN-06 — mandatory GraalJS sandbox gate on the mock dispatch stack (Pitfall 2/3).
 *
 * <p>Proves attack scripts fail with {@code script execution failed} 500 JSON while benign scripts
 * succeed; concurrent bad scripts do not stall the mock plane.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ScriptSandboxIT {

    private static int mockPort;

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
        // GraalJS cold start on interpreter-only JVM exceeds 1s; keep attack-case timeout semantics in tests.
        registry.add("mock.script.timeout-ms", () -> 10_000);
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
    void happyPath() {
        String path = "/script-happy-" + UUID.randomUUID();
        postEndpointWithBranches("GET", path, List.of(scriptBranch("return { status: 200, body: { ok: true } };")));

        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).contains("\"ok\":true");
    }

    @Test
    void infiniteLoopTimeout() {
        String path = "/script-loop-" + UUID.randomUUID();
        postEndpointWithBranches("GET", path, List.of(scriptBranch("while (true) {}")));

        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(500);
        assertThat(hit.body()).contains("script execution failed");
        assertThat(hit.body()).containsIgnoringCase("timeout");
    }

    @Test
    void javaTypeBlocked() {
        String path = "/script-java-type-" + UUID.randomUUID();
        postEndpointWithBranches(
                "GET",
                path,
                List.of(scriptBranch("var rt = Java.type('java.lang.Runtime'); return { body: 'pwned' };")));

        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(500);
        assertThat(hit.body()).contains("script execution failed");
    }

    @Test
    void fetchBlocked() {
        String path = "/script-fetch-" + UUID.randomUUID();
        postEndpointWithBranches("GET", path, List.of(scriptBranch("return fetch('http://example.com');")));

        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(500);
        assertThat(hit.body()).contains("script execution failed");
    }

    @Test
    void concurrentBadAndGoodScripts() throws Exception {
        String badPath = "/script-bad-" + UUID.randomUUID();
        String goodPath = "/script-good-" + UUID.randomUUID();
        postEndpointWithBranches("GET", badPath, List.of(scriptBranch("while (true) {}")));
        postEndpointWithBranches(
                "GET",
                goodPath,
                List.of(scriptBranch("return { status: 200, body: { healthy: true } };")));

        CompletableFuture<Hit> badFuture =
                CompletableFuture.supplyAsync(
                        () ->
                                mockClient()
                                        .get()
                                        .uri(badPath)
                                        .exchange(
                                                (req, res) ->
                                                        new Hit(
                                                                res.getStatusCode(),
                                                                res.bodyTo(String.class))));

        Hit goodHit =
                mockClient()
                        .get()
                        .uri(goodPath)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(goodHit.status().value()).isEqualTo(200);
        assertThat(goodHit.body()).contains("\"healthy\":true");

        Hit badHit = badFuture.get(15, TimeUnit.SECONDS);
        assertThat(badHit.status().value()).isEqualTo(500);
        assertThat(badHit.body()).contains("script execution failed");
    }

    private static MockConfig.ResponseBranch scriptBranch(String scriptBody) {
        return new MockConfig.ResponseBranch(
                UUID.randomUUID().toString(),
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
                MockConfig.BodyMode.SCRIPT,
                scriptBody,
                null,
                null,
                null,
                null);
    }

    private void postEndpointWithBranches(String method, String path, List<MockConfig.ResponseBranch> branches) {
        MockConfig config = new MockConfig(null, branches, null, null, null, null, null);
        CreateMockEndpointRequest request = new CreateMockEndpointRequest(method, path, config, 5, true);
        MockEndpointCreateResponse created =
                adminClient().post().uri("/api/endpoints").body(request).retrieve().body(MockEndpointCreateResponse.class);
        assertThat(created).isNotNull();
        assertThat(created.endpoint()).isNotNull();
    }

    private record Hit(HttpStatusCode status, String body) {}

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

package com.mockboard.dispatch;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * LIVE-01 + RESP-04 — save-then-instantly-callable, no restart (RED until 02-03 + 02-04).
 *
 * <p>Creates an endpoint on the admin plane and then IMMEDIATELY (same test, no restart) calls it
 * on {@code mock.port}, asserting the configured body and {@code Content-Type} round-trip through
 * the dispatch plane. The POST body is sent as a raw JSON string so the test does not depend on the
 * {@code MockConfig} record shape that 02-02 extends.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LiveReloadIT {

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
    void createdEndpointIsImmediatelyCallableOnMockPort() {
        // Unique path per run — (method, path) is a UNIQUE index and the H2 file DB persists.
        String path = "/live-" + UUID.randomUUID();
        String createJson = """
                {"method":"GET","path":"%s","config":{"contentType":"application/json","body":"{\\"live\\":true}"}}
                """.formatted(path);

        HttpStatusCode createStatus = adminClient().post().uri("/api/endpoints")
                .contentType(MediaType.APPLICATION_JSON)
                .body(createJson)
                .exchange((req, res) -> res.getStatusCode());

        assertThat(createStatus.value()).isEqualTo(201);

        Hit hit = mockClient().get().uri(path)
                .exchange((req, res) -> new Hit(
                        res.getStatusCode(),
                        res.getHeaders().getFirst("Content-Type"),
                        res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.contentType()).isNotNull();
        assertThat(hit.contentType()).startsWith("application/json");
        assertThat(hit.body()).isEqualTo("{\"live\":true}");
    }

    private record Hit(HttpStatusCode status, String contentType, String body) {
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

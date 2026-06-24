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
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * LIVE-02 — concurrent mock traffic during registry rebuild must never observe torn reads.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LiveReloadConcurrencyIT {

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
    void noTornReadsDuringSave() throws InterruptedException {
        String path = "/concurrent-" + UUID.randomUUID();
        String createBefore = """
                {"method":"GET","path":"%s","priority":5,"config":{"contentType":"text/plain","body":"before"}}
                """.formatted(path);

        HttpStatusCode createStatus = adminClient().post().uri("/api/endpoints")
                .contentType(MediaType.APPLICATION_JSON)
                .body(createBefore)
                .exchange((req, res) -> res.getStatusCode());
        assertThat(createStatus.value()).isEqualTo(201);

        List<String> bodies = new CopyOnWriteArrayList<>();
        List<Throwable> errors = new CopyOnWriteArrayList<>();
        Thread reader = Thread.ofVirtual().start(() -> {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
            while (System.nanoTime() < deadline) {
                try {
                    String body = mockClient().get().uri(path).retrieve().body(String.class);
                    if (body != null) {
                        bodies.add(body);
                    }
                } catch (Throwable t) {
                    errors.add(t);
                }
                try {
                    Thread.sleep(5);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        });

        Thread.sleep(200);

        String createAfter = """
                {"method":"GET","path":"%s","priority":1,"config":{"contentType":"text/plain","body":"after"}}
                """.formatted(path);
        HttpStatusCode updateStatus = adminClient().post().uri("/api/endpoints")
                .contentType(MediaType.APPLICATION_JSON)
                .body(createAfter)
                .exchange((req, res) -> res.getStatusCode());
        assertThat(updateStatus.value()).isEqualTo(201);

        reader.join(TimeUnit.SECONDS.toMillis(3));

        assertThat(errors).as("concurrent reads must not throw").isEmpty();
        assertThat(bodies).isNotEmpty();
        assertThat(bodies).allMatch(body -> "before".equals(body) || "after".equals(body));

        String finalBody = mockClient().get().uri(path).retrieve().body(String.class);
        assertThat(finalBody).isEqualTo("after");
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

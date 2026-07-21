package com.mockboard.dispatch;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.engine.matching.QueryMatchType;
import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.repository.MockEndpointRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.ArrayList;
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

    @Autowired
    MockEndpointRepository repository;

    @Autowired
    RouteRegistry registry;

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

    @Test
    void noTornReadsDuringMultiBranchUpdate() throws InterruptedException {
        String path = "/concurrent-branches-" + UUID.randomUUID();
        MockConfig.ResponseBranch specificBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        null,
                        false,
                        List.of(new MockConfig.QueryRule("tag", QueryMatchType.EXACT, "specific")),
                        null,
                        null,
                        200,
                        "text/plain",
                        null,
                        null,
                        "specific-body",
                        null,
                null,
                null,
                null);
        MockConfig.ResponseBranch defaultBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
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
                        "before",
                        null,
                null,
                null,
                null);
        MockConfig config = new MockConfig(null, List.of(specificBranch, defaultBranch), null, null, null, null, null);
        CreateMockEndpointRequest create =
                new CreateMockEndpointRequest("GET", path, config, 5, true);
        HttpStatusCode createStatus =
                adminClient().post().uri("/api/endpoints").body(create)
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

        MockEndpoint endpoint =
                repository.findAllByMethodAndPath("GET", path).stream().findFirst().orElseThrow();
        MockConfig existing = endpoint.getConfig();
        List<MockConfig.ResponseBranch> updatedBranches = new ArrayList<>();
        for (MockConfig.ResponseBranch branch : existing.responses()) {
            if (branch.isDefault()) {
                updatedBranches.add(
                        new MockConfig.ResponseBranch(
                                branch.id(),
                                branch.name(),
                                branch.enabled(),
                                branch.description(),
                                branch.isDefault(),
                                branch.queryRules(),
                                branch.headerRules(),
                                branch.bodyRule(),
                                branch.statusCode(),
                                branch.contentType(),
                                branch.headers(),
                                branch.bodyMode(),
                                "after",
                                branch.delayMs(),
                                branch.faultMode(),
                                branch.timeoutStyle(),
                                branch.malformedPreset()));
            } else {
                updatedBranches.add(branch);
            }
        }
        endpoint.setConfig(
                new MockConfig(
                        existing.description(),
                        updatedBranches,
                        existing.body(),
                        existing.contentType(),
                        existing.queryRules(),
                        existing.headerRules(),
                        existing.bodyRule()));
        repository.save(endpoint);
        registry.rebuild();

        reader.join(TimeUnit.SECONDS.toMillis(3));

        assertThat(errors).as("concurrent reads must not throw").isEmpty();
        assertThat(bodies).isNotEmpty();
        assertThat(bodies).allMatch(body -> "before".equals(body) || "after".equals(body));
        assertThat(bodies).noneMatch(body -> body.contains("{") && body.contains("before") && body.contains("after"));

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

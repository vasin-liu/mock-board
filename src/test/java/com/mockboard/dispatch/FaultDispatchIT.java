package com.mockboard.dispatch;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.MockEndpointResponse;
import com.mockboard.admin.dto.UpdateMockEndpointRequest;
import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.Nested;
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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * FAULT-01/FAULT-03 + LIVE-01 — delayed mock dispatch, saturation 503, and concurrency safety.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FaultDispatchIT {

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
    void fixedDelayAppliedBeforeResponse() {
        String path = "/delay-" + UUID.randomUUID();
        MockConfig.ResponseBranch branch = delayedBranch(400, "delayed-ok");
        postEndpoint("GET", path, List.of(branch));

        long start = System.nanoTime();
        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("delayed-ok");
        assertThat(elapsedMs).isGreaterThanOrEqualTo(280);
    }

    @Test
    void delayLiveReloadTakesEffectOnNextRequest() {
        String path = "/delay-reload-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        MockConfig.ResponseBranch branch =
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
                        "fast",
                        200);
        MockEndpointCreateResponse created = postEndpointReturning("GET", path, List.of(branch));

        long fastStart = System.nanoTime();
        mockClient().get().uri(path).retrieve().body(String.class);
        long fastElapsed = NANOSECONDS.toMillis(System.nanoTime() - fastStart);
        assertThat(fastElapsed).isLessThan(150);

        MockConfig updatedConfig =
                new MockConfig(
                        null,
                        List.of(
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
                                        "slow",
                                        400)),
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

        long slowStart = System.nanoTime();
        String body = mockClient().get().uri(path).retrieve().body(String.class);
        long slowElapsed = NANOSECONDS.toMillis(System.nanoTime() - slowStart);

        assertThat(body).isEqualTo("slow");
        assertThat(slowElapsed).isGreaterThanOrEqualTo(280);
    }

    @Nested
    class SaturatedPool {

        @DynamicPropertySource
        static void tinyPool(DynamicPropertyRegistry registry) {
            registry.add("mock.delay.pool-size", () -> 1);
            registry.add("mock.delay.queue-capacity", () -> 0);
        }

        @Test
        void returns503WhenDelayPoolSaturated() throws InterruptedException {
            String path = "/saturated-" + UUID.randomUUID();
            MockConfig.ResponseBranch branch = delayedBranch(800, "ok");
            postEndpoint("GET", path, List.of(branch));

            CountDownLatch firstStarted = new CountDownLatch(1);
            Thread holder =
                    Thread.startVirtualThread(
                            () -> {
                                firstStarted.countDown();
                                mockClient().get().uri(path).retrieve().body(String.class);
                            });
            assertThat(firstStarted.await(2, TimeUnit.SECONDS)).isTrue();
            Thread.sleep(80);

            Probe probe =
                    mockClient()
                            .get()
                            .uri(path)
                            .exchange(
                                    (req, res) ->
                                            new Probe(
                                                    res.getStatusCode(),
                                                    res.bodyTo(new org.springframework.core.ParameterizedTypeReference<Map<String, Object>>() {})));

            assertThat(probe.status().value()).isEqualTo(503);
            assertThat(probe.body()).containsEntry("error", "delay pool saturated");

            holder.join(3_000);
        }
    }

    @Test
    void concurrentDelayedRequestsCompleteWithoutDeadlock() throws InterruptedException {
        String path = "/concurrent-delay-" + UUID.randomUUID();
        MockConfig.ResponseBranch branch = delayedBranch(150, "ok");
        postEndpoint("GET", path, List.of(branch));

        int workers = 24;
        ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();
        CountDownLatch done = new CountDownLatch(workers);
        AtomicInteger successes = new AtomicInteger();

        long start = System.nanoTime();
        for (int i = 0; i < workers; i++) {
            pool.submit(
                    () -> {
                        try {
                            Hit hit =
                                    mockClient().get().uri(path)
                                            .exchange(
                                                    (req, res) ->
                                                            new Hit(
                                                                    res.getStatusCode(),
                                                                    res.bodyTo(String.class)));
                            if (hit.status().value() == 200 && "ok".equals(hit.body())) {
                                successes.incrementAndGet();
                            }
                        } finally {
                            done.countDown();
                        }
                    });
        }

        assertThat(done.await(15, TimeUnit.SECONDS)).isTrue();
        pool.shutdown();
        long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);

        assertThat(successes.get()).isEqualTo(workers);
        assertThat(elapsedMs).isLessThan(12_000);
    }

    private static MockConfig.ResponseBranch delayedBranch(int delayMs, String body) {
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
                "text/plain",
                null,
                null,
                body,
                delayMs);
    }

    private void postEndpoint(String method, String path, List<MockConfig.ResponseBranch> branches) {
        postEndpointReturning(method, path, branches);
    }

    private MockEndpointCreateResponse postEndpointReturning(
            String method, String path, List<MockConfig.ResponseBranch> branches) {
        MockConfig config = new MockConfig(null, branches, null, null, null, null, null);
        CreateMockEndpointRequest request = new CreateMockEndpointRequest(method, path, config, 5, true);
        MockEndpointCreateResponse created =
                adminClient().post().uri("/api/endpoints").body(request).retrieve().body(MockEndpointCreateResponse.class);
        assertThat(created).isNotNull();
        assertThat(created.endpoint()).isNotNull();
        return created;
    }

    private record Hit(HttpStatusCode status, String body) {}

    private record Probe(HttpStatusCode status, Map<String, Object> body) {}

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

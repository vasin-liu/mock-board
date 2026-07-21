package com.mockboard.dispatch;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** D-30 — delay pool saturation returns immediate 503 JSON. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FaultDispatchSaturatedIT {

    private static int mockPort;

    @DynamicPropertySource
    static void tinyPool(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
        registry.add("mock.delay.pool-size", () -> 1);
        registry.add("mock.delay.queue-capacity", () -> 0);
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
    void returns503WhenDelayPoolSaturated() throws InterruptedException {
        String path = "/saturated-" + UUID.randomUUID();
        MockConfig.ResponseBranch branch = delayedBranch(800, "ok");
        postEndpoint("GET", path, List.of(branch));

        assertAtLeastOneSaturated(path);
    }

    /**
     * FAULT-07 / D-13 — extended-fault schedules share DelayScheduler; saturation still 503 flat JSON.
     */
    @Test
    void saturatedExtendedFault() throws InterruptedException {
        String path = "/saturated-ext-" + UUID.randomUUID();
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
                        200,
                        "application/json",
                        null,
                        null,
                        "ignored",
                        500,
                        MockConfig.FaultMode.CONNECTION_RESET,
                        null,
                        null);
        postEndpoint("GET", path, List.of(branch));

        assertAtLeastOneSaturated(path);
    }

    /**
     * Tiny pool (size=1, queue=0): fire concurrent schedules; assert ≥1 Rejected → 503 flat JSON.
     * Avoids single-probe race where the second call slips in before the first claims the worker.
     */
    private void assertAtLeastOneSaturated(String path) throws InterruptedException {
        int workers = 4;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(workers);
        java.util.concurrent.atomic.AtomicInteger saturated = new java.util.concurrent.atomic.AtomicInteger();

        for (int i = 0; i < workers; i++) {
            Thread.startVirtualThread(
                    () -> {
                        try {
                            start.await(2, TimeUnit.SECONDS);
                            Probe probe =
                                    mockClient()
                                            .get()
                                            .uri(path)
                                            .exchange(
                                                    (req, res) -> {
                                                        String raw = res.bodyTo(String.class);
                                                        Map<String, Object> body = Map.of();
                                                        if (raw != null && raw.contains("delay pool saturated")) {
                                                            body = Map.of("error", "delay pool saturated");
                                                        }
                                                        return new Probe(res.getStatusCode(), body, raw);
                                                    });
                            if (probe.status().value() == 503
                                    && "delay pool saturated".equals(probe.body().get("error"))) {
                                saturated.incrementAndGet();
                            }
                        } catch (Exception ignored) {
                            // connection_reset / client errors on non-saturated winners
                        } finally {
                            done.countDown();
                        }
                    });
        }
        start.countDown();
        assertThat(done.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(saturated.get()).isGreaterThanOrEqualTo(1);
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
                delayMs,
                null,
                null,
                null);
    }

    private void postEndpoint(String method, String path, List<MockConfig.ResponseBranch> branches) {
        MockConfig config = new MockConfig(null, branches, null, null, null, null, null);
        CreateMockEndpointRequest request = new CreateMockEndpointRequest(method, path, config, 5, true);
        adminClient().post().uri("/api/endpoints").body(request).retrieve().body(Void.class);
    }

    private record Probe(HttpStatusCode status, Map<String, Object> body, String raw) {}

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

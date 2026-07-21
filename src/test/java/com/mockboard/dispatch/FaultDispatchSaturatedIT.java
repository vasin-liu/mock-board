package com.mockboard.dispatch;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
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
                                                res.bodyTo(new ParameterizedTypeReference<Map<String, Object>>() {})));

        assertThat(probe.status().value()).isEqualTo(503);
        assertThat(probe.body()).containsEntry("error", "delay pool saturated");

        holder.join(3_000);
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

        CountDownLatch firstStarted = new CountDownLatch(1);
        Thread holder =
                Thread.startVirtualThread(
                        () -> {
                            firstStarted.countDown();
                            try {
                                mockClient().get().uri(path).retrieve().body(String.class);
                            } catch (Exception ignored) {
                                // connection_reset expected for the holder once it runs
                            }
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
                                                res.bodyTo(new ParameterizedTypeReference<Map<String, Object>>() {})));

        assertThat(probe.status().value()).isEqualTo(503);
        assertThat(probe.body()).containsEntry("error", "delay pool saturated");

        holder.join(3_000);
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

    private record Probe(HttpStatusCode status, Map<String, Object> body) {}

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

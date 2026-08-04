package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.UpdateGlobalSettingsRequest;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.RequestLog;
import com.mockboard.dispatch.RequestSnapshotCapture;
import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.repository.MockEndpointRepository;
import com.mockboard.repository.RequestLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * LOG-01/02/03 — mock call → async log → admin API verification (D-12, D-18).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RequestLogIT {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP =
            new ParameterizedTypeReference<>() {};

    private static int mockPort;

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
        registry.add(
                "spring.datasource.url",
                () -> "jdbc:h2:mem:reqlog-"
                        + UUID.randomUUID()
                        + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON");
        registry.add("spring.flyway.placeholders.jsonFormat", () -> "FORMAT JSON");
    }

    @Value("${local.server.port}")
    int serverPort;

    @Autowired
    MockEndpointRepository endpointRepository;

    @Autowired
    RequestLogRepository requestLogRepository;

    @Autowired
    RouteRegistry routeRegistry;

    private RestClient adminClient() {
        return RestClient.create("http://localhost:" + serverPort);
    }

    private RestClient mockClient() {
        return RestClient.create("http://localhost:" + mockPort);
    }

    @BeforeEach
    void resetState() {
        endpointRepository.deleteAllInBatch();
        routeRegistry.rebuild();
        try {
            adminClient().delete().uri("/api/logs").retrieve().toBodilessEntity();
        } catch (Exception ignored) {
        }
        try {
            adminClient()
                    .put()
                    .uri("/api/settings")
                    .body(new UpdateGlobalSettingsRequest(null, null, null))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ignored) {
        }
    }

    private void mockGet(String path) {
        mockClient()
                .get()
                .uri(path)
                .exchange((request, response) -> response.getStatusCode());
    }

    private void mockPost(String path, String body) {
        mockClient()
                .post()
                .uri(path)
                .body(body)
                .exchange((request, response) -> response.getStatusCode());
    }

    @Test
    void matchedCallProducesLogWithAttribution() throws InterruptedException {
        String path = "/log-matched-" + UUID.randomUUID();
        postEndpoint("POST", path, List.of(defaultBranch("{\"ok\":true}")));

        mockPost(path, "{\"x\":1}");

        Map<String, Object> row = waitForLog(path, "matched", 8_000);
        assertThat(row.get("attributionSummary")).isNotNull();
        assertThat(row.get("endpointId")).isNotNull();
        assertThat(row.get("branchId")).isNotNull();
        @SuppressWarnings("unchecked")
        Map<String, Object> attribution = (Map<String, Object>) row.get("attribution");
        assertThat(attribution).isNotNull();
        assertThat(attribution.get("scoringNarrative")).isNotNull();
    }

    @Test
    void delayDurationIncludesWait() throws InterruptedException {
        String path = "/log-delay-" + UUID.randomUUID();
        MockConfig.ResponseBranch branch = delayedBranch(500, "delayed");
        postEndpoint("GET", path, List.of(branch));

        mockGet(path);

        Map<String, Object> row = waitForLog(path, "matched", 10_000);
        Number durationMs = (Number) row.get("durationMs");
        assertThat(durationMs.longValue()).isGreaterThanOrEqualTo(200);
        assertThat(row.get("delayMs")).isEqualTo(500);
    }

    @Test
    void noMatch404Logged() throws InterruptedException {
        String path = "/no-match-" + UUID.randomUUID();
        mockGet(path);

        Map<String, Object> row = waitForLog(path, "no_match", 8_000);
        assertThat(row.get("statusCode")).isEqualTo(404);
        @SuppressWarnings("unchecked")
        Map<String, Object> attribution = (Map<String, Object>) row.get("attribution");
        assertThat(attribution.get("explanation")).asString().contains("无接口匹配");
    }

    @Test
    void globalFallbackLogged() throws InterruptedException {
        UpdateGlobalSettingsRequest settings =
                new UpdateGlobalSettingsRequest(503, "{\"err\":\"down\"}", "application/json");
        adminClient().put().uri("/api/settings").body(settings).retrieve().toBodilessEntity();

        String path = "/global-fb-" + UUID.randomUUID();
        mockGet(path);

        Map<String, Object> row = waitForLog(path, "global_fallback", 8_000);
        assertThat(row.get("statusCode")).isEqualTo(503);
        @SuppressWarnings("unchecked")
        Map<String, Object> attribution = (Map<String, Object>) row.get("attribution");
        assertThat(attribution.get("explanation")).asString().contains("全局兜底");
    }

    @Test
    void catchallLoggedAsCatchallOutcome() throws InterruptedException {
        UpdateGlobalSettingsRequest settings =
                new UpdateGlobalSettingsRequest(503, "{\"err\":\"down\"}", "application/json");
        adminClient().put().uri("/api/settings").body(settings).retrieve().toBodilessEntity();

        adminClient()
                .post()
                .uri("/api/endpoints")
                .body(new CreateMockEndpointRequest(
                        "ANY",
                        "/**",
                        new MockConfig(null, "{\"catch\":true}", "application/json"),
                        99,
                        true))
                .retrieve()
                .toBodilessEntity();

        String path = "/catchall-" + UUID.randomUUID();
        mockGet(path);

        Map<String, Object> row = waitForLog(path, "catchall", 8_000);
        assertThat(row.get("statusCode")).isEqualTo(200);
    }

    @Test
    void listLogsPaginated() throws InterruptedException {
        String pathA = "/page-a-" + UUID.randomUUID();
        String pathB = "/page-b-" + UUID.randomUUID();
        postEndpoint("GET", pathA, List.of(defaultBranch("a")));
        postEndpoint("GET", pathB, List.of(defaultBranch("b")));

        mockGet(pathA);
        mockGet(pathB);

        waitForLog(pathB, "matched", 8_000);

        Map<String, Object> page =
                adminClient()
                        .get()
                        .uri(uri -> uri.path("/api/logs").queryParam("page", 0).queryParam("size", 1).build())
                        .retrieve()
                        .body(JSON_MAP);

        assertThat(page).isNotNull();
        assertThat(page.get("totalElements")).isEqualTo(2);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> content = (List<Map<String, Object>>) page.get("content");
        assertThat(content).hasSize(1);
    }

    @Test
    void queueOverflowDropsLogsWithoutBlockingMock() {
        String path = "/overflow-" + UUID.randomUUID();
        postEndpoint("GET", path, List.of(defaultBranch("ok")));

        long start = System.nanoTime();
        for (int i = 0; i < 20; i++) {
            mockGet(path);
        }
        long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);

        assertThat(elapsedMs).isLessThan(15_000);
    }

    @Test
    void deleteClearsAllLogs() throws InterruptedException {
        String path = "/delete-me-" + UUID.randomUUID();
        postEndpoint("GET", path, List.of(defaultBranch("x")));
        mockGet(path);
        waitForLog(path, "matched", 8_000);

        adminClient().delete().uri("/api/logs").retrieve().toBodilessEntity();

        Map<String, Object> page = adminClient().get().uri("/api/logs").retrieve().body(JSON_MAP);
        assertThat(((Number) page.get("totalElements")).longValue()).isZero();
    }

    private Map<String, Object> waitForLog(String path, String outcome, long timeoutMs)
            throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            Map<String, Object> page = adminClient().get().uri("/api/logs?size=50").retrieve().body(JSON_MAP);
            if (page != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> content = (List<Map<String, Object>>) page.get("content");
                if (content != null) {
                    for (Map<String, Object> row : content) {
                        if (path.equals(row.get("normalizedPath")) && outcome.equals(row.get("outcome"))) {
                            return row;
                        }
                    }
                }
            }
            Thread.sleep(100);
        }
        throw new AssertionError("No log row for path=" + path + " outcome=" + outcome + " within " + timeoutMs + "ms");
    }

    private static MockConfig.ResponseBranch defaultBranch(String body) {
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
                null,
                body,
                null,
                null,
                null,
                null);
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

    private MockEndpointCreateResponse postEndpoint(
            String method, String path, List<MockConfig.ResponseBranch> branches) {
        MockConfig config = new MockConfig(null, branches, null, null, null, null, null);
        CreateMockEndpointRequest request = new CreateMockEndpointRequest(method, path, config, 5, true);
        MockEndpointCreateResponse created =
                adminClient().post().uri("/api/endpoints").body(request).retrieve().body(MockEndpointCreateResponse.class);
        assertThat(created).isNotNull();
        return created;
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }

    @Nested
    @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
    class DelaySaturatedCase {

        @DynamicPropertySource
        static void tinyDelayPool(DynamicPropertyRegistry registry) {
            registry.add("mock.port", () -> mockPort);
            registry.add("mock.delay.pool-size", () -> 1);
            registry.add("mock.delay.queue-capacity", () -> 0);
            registry.add(
                    "spring.datasource.url",
                    () -> "jdbc:h2:mem:reqlog-delay-"
                            + UUID.randomUUID()
                            + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON");
            registry.add("spring.flyway.placeholders.jsonFormat", () -> "FORMAT JSON");
        }

        @Value("${local.server.port}")
        int nestedServerPort;

        @Test
        void delaySaturated503Logged() throws InterruptedException {
            RestClient admin = RestClient.create("http://localhost:" + nestedServerPort);
            RestClient mock = RestClient.create("http://localhost:" + mockPort);

            String path = "/delay-sat-" + UUID.randomUUID();
            MockConfig config = new MockConfig(null, List.of(delayedBranch(800, "ok")), null, null, null, null, null);
            admin.post()
                    .uri("/api/endpoints")
                    .body(new CreateMockEndpointRequest("GET", path, config, 5, true))
                    .retrieve()
                    .toBodilessEntity();

            CountDownLatch firstStarted = new CountDownLatch(1);
            Thread holder =
                    Thread.startVirtualThread(
                            () -> {
                                firstStarted.countDown();
                                mock.get().uri(path).exchange((req, res) -> res.bodyTo(String.class));
                            });
            assertThat(firstStarted.await(2, TimeUnit.SECONDS)).isTrue();
            Thread.sleep(80);

            mock.get().uri(path).exchange((req, res) -> res.getStatusCode());

            Map<String, Object> row = waitForLog(admin, path, "delay_saturated", 8_000);
            assertThat(row.get("statusCode")).isEqualTo(503);
            assertThat(row.get("delaySaturated")).isEqualTo(true);

            holder.join(3_000);
        }
    }

    @Nested
    @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
    class RetentionCase {

        @DynamicPropertySource
        static void lowRetention(DynamicPropertyRegistry registry) {
            registry.add("mock.port", () -> mockPort);
            registry.add("mock.logs.retention-limit", () -> 3);
            registry.add("mock.logs.queue-capacity", () -> 100);
            registry.add("mock.logs.batch-size", () -> 10);
            registry.add("mock.logs.flush-interval-ms", () -> 100);
            registry.add(
                    "spring.datasource.url",
                    () -> "jdbc:h2:mem:reqlog-retention-"
                            + UUID.randomUUID()
                            + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON");
            registry.add("spring.flyway.placeholders.jsonFormat", () -> "FORMAT JSON");
        }

        @Value("${local.server.port}")
        int nestedServerPort;

        @Test
        void retentionFifoEviction() throws InterruptedException {
            RestClient admin = RestClient.create("http://localhost:" + nestedServerPort);
            RestClient mock = RestClient.create("http://localhost:" + mockPort);
            try {
                admin.delete().uri("/api/logs").retrieve().toBodilessEntity();
            } catch (Exception ignored) {
            }

            for (int i = 0; i < 5; i++) {
                String path = "/retention-" + i + "-" + UUID.randomUUID();
                MockConfig config = new MockConfig(null, List.of(defaultBranch("x")), null, null, null, null, null);
                admin.post()
                        .uri("/api/endpoints")
                        .body(new CreateMockEndpointRequest("GET", path, config, 5, true))
                        .retrieve()
                        .toBodilessEntity();
                mock.get().uri(path).exchange((req, res) -> res.getStatusCode());
                waitForLog(admin, path, "matched", 8_000);
            }

            Map<String, Object> page = admin.get().uri("/api/logs?size=100").retrieve().body(JSON_MAP);
            assertThat(((Number) page.get("totalElements")).longValue()).isLessThanOrEqualTo(3);
        }
    }

    /**
     * SNAP-01/02/04 persist-path + D-14 list/detail API ITs (D-01, D-02, D-09, D-11, D-16).
     * Nested contexts keep product default-off separate from enabled capture (T-20-07).
     */
    @Nested
    class SnapshotCapture {

        @Nested
        @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
        class DefaultOff {

            @DynamicPropertySource
            static void defaultOff(DynamicPropertyRegistry registry) {
                registry.add("mock.port", () -> mockPort);
                registry.add("mock.logs.snapshot-enabled", () -> "false");
                registry.add("mock.logs.flush-interval-ms", () -> "50");
                registry.add("mock.logs.batch-size", () -> "1");
                registry.add(
                        "spring.datasource.url",
                        () -> "jdbc:h2:mem:reqlog-snap-off-"
                                + UUID.randomUUID()
                                + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON");
                registry.add("spring.flyway.placeholders.jsonFormat", () -> "FORMAT JSON");
            }

            @Value("${local.server.port}")
            int nestedServerPort;

            @Autowired
            RequestLogRepository logRepository;

            @Autowired
            MockEndpointRepository endpointRepository;

            @Autowired
            RouteRegistry routeRegistry;

            @BeforeEach
            void reset() {
                endpointRepository.deleteAllInBatch();
                routeRegistry.rebuild();
                try {
                    RestClient.create("http://localhost:" + nestedServerPort)
                            .delete()
                            .uri("/api/logs")
                            .retrieve()
                            .toBodilessEntity();
                } catch (Exception ignored) {
                }
            }

            @Test
            void snapshotDisabled_storesNoBodyQueryOrHeaders() throws InterruptedException {
                RestClient admin = RestClient.create("http://localhost:" + nestedServerPort);
                RestClient mock = RestClient.create("http://localhost:" + mockPort);
                String path = "/snap-off-" + UUID.randomUUID();

                MockConfig config =
                        new MockConfig(null, List.of(defaultBranch("{\"ok\":true}")), null, null, null, null, null);
                admin.post()
                        .uri("/api/endpoints")
                        .body(new CreateMockEndpointRequest("POST", path, config, 5, true))
                        .retrieve()
                        .toBodilessEntity();

                mock.post()
                        .uri(path + "?q=1")
                        .header("Authorization", "Bearer secret-token")
                        .header("Cookie", "session=abc")
                        .header("Content-Type", "application/json")
                        .body("{\"secret\":true}")
                        .exchange((request, response) -> response.getStatusCode());

                Map<String, Object> listRow = waitForLog(admin, path, "matched", 8_000);
                assertListOmitsSnapshotPayload(listRow);
                assertThat(listRow.get("requestSnapshotPresent")).isEqualTo(false);
                assertThat(listRow.get("requestSnapshotTruncated")).isEqualTo(false);
                assertThat(listRow.get("seedCompleteness")).isEqualTo("method_path_only");
                assertThat(listRow.get("warnings")).asList().isNotEmpty();

                RequestLog saved = waitForPersistedLog(logRepository, path, 8_000);
                assertThat(saved.isRequestSnapshotPresent()).isFalse();
                assertThat(saved.isRequestSnapshotTruncated()).isFalse();
                assertThat(saved.getRequestQuery()).isNull();
                assertThat(saved.getRequestHeaders()).isNull();
                assertThat(saved.getRequestBodyText()).isNull();

                Map<String, Object> detail =
                        admin.get()
                                .uri("/api/logs/{id}", saved.getId())
                                .retrieve()
                                .body(JSON_MAP);
                assertThat(detail).isNotNull();
                assertThat(detail.get("seedCompleteness")).isEqualTo("method_path_only");
                assertThat(detail.get("requestSnapshotPresent")).isEqualTo(false);
                assertThat(detail.get("requestBodyText")).isNull();
                assertThat(detail.get("requestQuery")).isNull();
                assertThat(detail.get("requestHeaders")).isNull();
            }
        }

        @Nested
        @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
        class WhenEnabled {

            @DynamicPropertySource
            static void enableSnapshot(DynamicPropertyRegistry registry) {
                registry.add("mock.port", () -> mockPort);
                registry.add("mock.logs.snapshot-enabled", () -> "true");
                registry.add("mock.logs.snapshot-body-max-bytes", () -> "64");
                registry.add("mock.logs.flush-interval-ms", () -> "50");
                registry.add("mock.logs.batch-size", () -> "1");
                registry.add(
                        "spring.datasource.url",
                        () -> "jdbc:h2:mem:reqlog-snap-on-"
                                + UUID.randomUUID()
                                + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON");
                registry.add("spring.flyway.placeholders.jsonFormat", () -> "FORMAT JSON");
            }

            @Value("${local.server.port}")
            int nestedServerPort;

            @Autowired
            RequestLogRepository logRepository;

            @Autowired
            MockEndpointRepository endpointRepository;

            @Autowired
            RouteRegistry routeRegistry;

            @BeforeEach
            void resetEnabledState() {
                endpointRepository.deleteAllInBatch();
                routeRegistry.rebuild();
                try {
                    RestClient.create("http://localhost:" + nestedServerPort)
                            .delete()
                            .uri("/api/logs")
                            .retrieve()
                            .toBodilessEntity();
                } catch (Exception ignored) {
                }
            }

            @Test
            void snapshotEnabled_oversizeBody_setsTruncatedAndRespectsCap() throws InterruptedException {
                RestClient admin = RestClient.create("http://localhost:" + nestedServerPort);
                RestClient mock = RestClient.create("http://localhost:" + mockPort);
                String path = "/snap-oversize-" + UUID.randomUUID();
                String body = "x".repeat(200);

                MockConfig config =
                        new MockConfig(null, List.of(defaultBranch("{\"ok\":true}")), null, null, null, null, null);
                admin.post()
                        .uri("/api/endpoints")
                        .body(new CreateMockEndpointRequest("POST", path, config, 5, true))
                        .retrieve()
                        .toBodilessEntity();

                mock.post()
                        .uri(path)
                        .header("Content-Type", "application/json")
                        .body(body)
                        .exchange((request, response) -> response.getStatusCode());

                waitForLog(admin, path, "matched", 8_000);
                RequestLog saved = waitForPersistedLog(logRepository, path, 8_000);

                assertThat(saved.isRequestSnapshotPresent()).isTrue();
                assertThat(saved.isRequestSnapshotTruncated()).isTrue();
                assertThat(saved.getRequestBodyText()).isNotNull();
                assertThat(saved.getRequestBodyText().getBytes(java.nio.charset.StandardCharsets.UTF_8).length)
                        .isLessThanOrEqualTo(64);
                // Match buffer (1 MiB) still holds full body — independent of snapshot cap (D-07).
                assertThat(saved.isRequestBodyTruncated()).isFalse();
            }

            @Test
            void snapshotEnabled_authorizationHeaderNotPersistedAsPlaintext()
                    throws InterruptedException {
                RestClient admin = RestClient.create("http://localhost:" + nestedServerPort);
                RestClient mock = RestClient.create("http://localhost:" + mockPort);
                String path = "/snap-auth-" + UUID.randomUUID();
                String body = "{\"ok\":true}";

                MockConfig config =
                        new MockConfig(null, List.of(defaultBranch("{\"ok\":true}")), null, null, null, null, null);
                admin.post()
                        .uri("/api/endpoints")
                        .body(new CreateMockEndpointRequest("POST", path, config, 5, true))
                        .retrieve()
                        .toBodilessEntity();

                mock.post()
                        .uri(path + "?user=1")
                        .header("Authorization", "Bearer cleartext-secret")
                        .header("Cookie", "sid=cleartext-cookie")
                        .header("X-Trace", "keep-me")
                        .header("Content-Type", "application/json")
                        .body(body)
                        .exchange((request, response) -> response.getStatusCode());

                waitForLog(admin, path, "matched", 8_000);
                RequestLog saved = waitForPersistedLog(logRepository, path, 8_000);

                assertThat(saved.isRequestSnapshotPresent()).isTrue();
                assertThat(saved.isRequestSnapshotTruncated()).isFalse();
                assertThat(saved.getRequestBodyText()).isEqualTo(body);
                assertThat(saved.getRequestQuery()).containsKey("user");
                assertThat(saved.getRequestHeaders())
                        .containsEntry("authorization", RequestSnapshotCapture.REDACT_SENTINEL)
                        .containsEntry("cookie", RequestSnapshotCapture.REDACT_SENTINEL)
                        .containsEntry("x-trace", "keep-me");
                assertThat(saved.getRequestHeaders().values())
                        .doesNotContain("Bearer cleartext-secret", "sid=cleartext-cookie");
            }

            @Test
            void listOmitsBodyFields_detailByIdReturnsSnapshot() throws InterruptedException {
                RestClient admin = RestClient.create("http://localhost:" + nestedServerPort);
                RestClient mock = RestClient.create("http://localhost:" + mockPort);
                String path = "/snap-detail-" + UUID.randomUUID();
                String body = "{\"seed\":true}";

                MockConfig config =
                        new MockConfig(null, List.of(defaultBranch("{\"ok\":true}")), null, null, null, null, null);
                admin.post()
                        .uri("/api/endpoints")
                        .body(new CreateMockEndpointRequest("POST", path, config, 5, true))
                        .retrieve()
                        .toBodilessEntity();

                mock.post()
                        .uri(path + "?user=42")
                        .header("Authorization", "Bearer cleartext-secret")
                        .header("X-Trace", "keep-me")
                        .header("Content-Type", "application/json")
                        .body(body)
                        .exchange((request, response) -> response.getStatusCode());

                Map<String, Object> listRow = waitForLog(admin, path, "matched", 8_000);
                assertListOmitsSnapshotPayload(listRow);
                assertThat(listRow.get("requestSnapshotPresent")).isEqualTo(true);
                assertThat(listRow.get("requestSnapshotTruncated")).isEqualTo(false);
                assertThat(listRow.get("seedCompleteness")).isEqualTo("body_full");
                assertThat(listRow.get("warnings")).asList().isEmpty();

                Object id = listRow.get("id");
                Map<String, Object> detail =
                        admin.get().uri("/api/logs/{id}", id).retrieve().body(JSON_MAP);
                assertThat(detail).isNotNull();
                assertThat(detail.get("seedCompleteness")).isEqualTo("body_full");
                assertThat(detail.get("requestBodyText")).isEqualTo(body);
                assertThat(detail.get("requestQuery")).isInstanceOf(Map.class);
                @SuppressWarnings("unchecked")
                Map<String, Object> query = (Map<String, Object>) detail.get("requestQuery");
                assertThat(query).containsKey("user");
                @SuppressWarnings("unchecked")
                Map<String, Object> headers = (Map<String, Object>) detail.get("requestHeaders");
                assertThat(headers)
                        .containsEntry("authorization", RequestSnapshotCapture.REDACT_SENTINEL)
                        .containsEntry("x-trace", "keep-me");
                assertThat(headers.values()).doesNotContain("Bearer cleartext-secret");
            }

            @Test
            void detailUnknownId_returns404ProblemDetail() {
                RestClient admin = RestClient.create("http://localhost:" + nestedServerPort);
                UUID missing = UUID.randomUUID();
                assertThatThrownBy(
                                () -> admin.get()
                                        .uri("/api/logs/{id}", missing)
                                        .retrieve()
                                        .toBodilessEntity())
                        .isInstanceOf(RestClientResponseException.class)
                        .satisfies(
                                ex -> {
                                    RestClientResponseException rce = (RestClientResponseException) ex;
                                    assertThat(rce.getStatusCode().value()).isEqualTo(404);
                                    Map<String, Object> problem = rce.getResponseBodyAs(JSON_MAP);
                                    assertThat(problem).containsEntry("title", "Resource Not Found");
                                    assertThat(String.valueOf(problem.get("detail")))
                                            .contains("Request log not found");
                                });
            }

            @Test
            void snapshotEnabled_oversizeBody_detailReportsBodyPartial() throws InterruptedException {
                RestClient admin = RestClient.create("http://localhost:" + nestedServerPort);
                RestClient mock = RestClient.create("http://localhost:" + mockPort);
                String path = "/snap-partial-" + UUID.randomUUID();
                String body = "x".repeat(200);

                MockConfig config =
                        new MockConfig(null, List.of(defaultBranch("{\"ok\":true}")), null, null, null, null, null);
                admin.post()
                        .uri("/api/endpoints")
                        .body(new CreateMockEndpointRequest("POST", path, config, 5, true))
                        .retrieve()
                        .toBodilessEntity();

                mock.post()
                        .uri(path)
                        .header("Content-Type", "application/json")
                        .body(body)
                        .exchange((request, response) -> response.getStatusCode());

                Map<String, Object> listRow = waitForLog(admin, path, "matched", 8_000);
                assertListOmitsSnapshotPayload(listRow);
                assertThat(listRow.get("requestSnapshotTruncated")).isEqualTo(true);
                assertThat(listRow.get("seedCompleteness")).isEqualTo("body_partial");
                assertThat(listRow.get("warnings")).asList().isNotEmpty();

                Map<String, Object> detail =
                        admin.get()
                                .uri("/api/logs/{id}", listRow.get("id"))
                                .retrieve()
                                .body(JSON_MAP);
                assertThat(detail).isNotNull();
                assertThat(detail.get("seedCompleteness")).isEqualTo("body_partial");
                assertThat(detail.get("requestSnapshotTruncated")).isEqualTo(true);
                assertThat(detail.get("requestBodyText")).isInstanceOf(String.class);
                assertThat(((String) detail.get("requestBodyText"))
                                .getBytes(java.nio.charset.StandardCharsets.UTF_8)
                                .length)
                        .isLessThanOrEqualTo(64);
                assertThat(detail.get("warnings")).asList().isNotEmpty();
            }
        }
    }

    private static void assertListOmitsSnapshotPayload(Map<String, Object> row) {
        assertThat(row.get("requestQuery")).isNull();
        assertThat(row.get("requestHeaders")).isNull();
        assertThat(row.get("requestBodyText")).isNull();
        assertThat(row).containsKeys(
                "requestSnapshotPresent",
                "requestSnapshotTruncated",
                "seedCompleteness",
                "warnings");
    }

    private static RequestLog waitForPersistedLog(
            RequestLogRepository repository, String path, long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            List<RequestLog> rows =
                    repository.findAll().stream()
                            .filter(log -> path.equals(log.getNormalizedPath()))
                            .toList();
            if (!rows.isEmpty()) {
                return rows.getFirst();
            }
            Thread.sleep(50);
        }
        throw new AssertionError("No persisted log for path=" + path + " within " + timeoutMs + "ms");
    }

    private static Map<String, Object> waitForLog(RestClient admin, String path, String outcome, long timeoutMs)
            throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            Map<String, Object> page = admin.get().uri("/api/logs?size=50").retrieve().body(JSON_MAP);
            if (page != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> content = (List<Map<String, Object>>) page.get("content");
                if (content != null) {
                    for (Map<String, Object> row : content) {
                        if (path.equals(row.get("normalizedPath")) && outcome.equals(row.get("outcome"))) {
                            return row;
                        }
                    }
                }
            }
            Thread.sleep(100);
        }
        throw new AssertionError("No log row for path=" + path + " outcome=" + outcome);
    }
}

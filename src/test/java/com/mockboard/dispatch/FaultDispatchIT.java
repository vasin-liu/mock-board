package com.mockboard.dispatch;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointResponse;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.UpdateGlobalSettingsRequest;
import com.mockboard.admin.dto.UpdateMockEndpointRequest;
import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.QueryMatchType;
import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.repository.MockEndpointRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Instant;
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
 * FAULT-01/FAULT-02/FAULT-03 + LIVE-01 — delayed mock dispatch, error injection via branch
 * status/body, delay+error overlay, and concurrency safety.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FaultDispatchIT {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP =
            new ParameterizedTypeReference<>() {};

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static int mockPort;

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }

    @Value("${local.server.port}")
    int serverPort;

    @Autowired
    MockEndpointRepository repository;

    @Autowired
    RouteRegistry routeRegistry;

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
        assertThat(elapsedMs).isGreaterThanOrEqualTo(250);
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
                        null,
                null,
                null,
                null);
        MockEndpointCreateResponse created = postEndpointReturning("GET", path, List.of(branch));

        long fastStart = System.nanoTime();
        mockClient().get().uri(path).retrieve().body(String.class);
        long fastElapsed = NANOSECONDS.toMillis(System.nanoTime() - fastStart);
        assertThat(fastElapsed).isLessThan(250);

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
                                        400,
                null,
                null,
                null)),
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
        assertThat(elapsedMs).isLessThan(20_000);
    }

    @Test
    void status500UsesBranchStatusBodyAndHeadersWithoutFaultField() {
        String path = "/fault-500-" + UUID.randomUUID();
        List<MockConfig.ResponseHeader> headers =
                List.of(
                        new MockConfig.ResponseHeader("X-Error-Code", "E500"),
                        new MockConfig.ResponseHeader("X-Mock-Fault", "absent"));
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
                        "application/json",
                        headers,
                        null,
                        "{\"error\":\"server blew up\"}",
                        null,
                null,
                null,
                null);
        MockEndpointCreateResponse created = postEndpointReturning("GET", path, List.of(branch));

        HeaderProbe probe =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new HeaderProbe(res.getStatusCode(), res.getHeaders(), res.bodyTo(String.class)));

        assertThat(probe.status().value()).isEqualTo(500);
        assertThat(probe.body()).isEqualTo("{\"error\":\"server blew up\"}");
        assertThat(probe.headers().getFirst("X-Error-Code")).isEqualTo("E500");
        assertThat(probe.headers().getFirst("X-Mock-Fault")).isEqualTo("absent");

        MockEndpointResponse stored =
                adminClient()
                        .get()
                        .uri("/api/endpoints/" + created.endpoint().id())
                        .retrieve()
                        .body(MockEndpointResponse.class);
        assertThat(stored).isNotNull();
        assertThat(stored.config().responses()).hasSize(1);
        MockConfig.ResponseBranch storedBranch = stored.config().responses().getFirst();
        assertThat(storedBranch.statusCode()).isEqualTo(500);
        assertThat(storedBranch.body()).isEqualTo("{\"error\":\"server blew up\"}");
        assertThat(storedBranch.delayMs()).isNull();
        assertThat(OBJECT_MAPPER.valueToTree(storedBranch).has("fault")).isFalse();
    }

    @Test
    void delayAndStatus500OverlayWaitsThenReturnsConfiguredPayload() {
        String path = "/delay-500-" + UUID.randomUUID();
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
                        "application/json",
                        null,
                        null,
                        "{\"error\":\"delayed failure\"}",
                        400,
                null,
                null,
                null);
        postEndpoint("GET", path, List.of(branch));

        long start = System.nanoTime();
        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);

        assertThat(elapsedMs).isGreaterThanOrEqualTo(250);
        assertThat(hit.status().value()).isEqualTo(500);
        assertThat(hit.body()).isEqualTo("{\"error\":\"delayed failure\"}");
    }

    @Test
    void delayBeforeTemplateNowReflectsPostDelayInstant() throws Exception {
        String path = "/delay-now-" + UUID.randomUUID();
        int delayMs = 400;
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
                        MockConfig.BodyMode.TEMPLATE,
                        "{\"ts\":\"{{now}}\"}",
                        delayMs,
                        null,
                        null,
                        null);
        postEndpoint("GET", path, List.of(branch));

        Instant before = Instant.now();
        long start = System.nanoTime();
        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(elapsedMs).isGreaterThanOrEqualTo(250);
        JsonNode json = OBJECT_MAPPER.readTree(hit.body());
        Instant rendered = Instant.parse(json.get("ts").asText());
        assertThat(rendered).isAfterOrEqualTo(before.plusMillis(delayMs - 120));
    }

    @Test
    void defaultBranchMayCombineDelayAndErrorStatus() {
        String path = "/default-delay-err-" + UUID.randomUUID();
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
                        503,
                        "application/json",
                        null,
                        null,
                        "{\"error\":\"default down\"}",
                        350,
                null,
                null,
                null);
        postEndpoint("GET", path, List.of(branch));

        long start = System.nanoTime();
        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);

        assertThat(elapsedMs).isGreaterThanOrEqualTo(220);
        assertThat(hit.status().value()).isEqualTo(503);
        assertThat(hit.body()).isEqualTo("{\"error\":\"default down\"}");
    }

    @Test
    void delayedTemplateRenderFailureReturnsTemplateErrorJson() {
        String path = "/delay-tpl-fail-" + UUID.randomUUID();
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
                        MockConfig.BodyMode.TEMPLATE,
                        "{\"x\":\"{{faker 'name.badMethod'}}\"}",
                        350,
                null,
                null,
                null);
        postEndpoint("GET", path, List.of(branch));

        long start = System.nanoTime();
        Probe probe =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Probe(res.getStatusCode(), res.bodyTo(JSON_MAP)));
        long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);

        assertThat(elapsedMs).isGreaterThanOrEqualTo(220);
        assertThat(probe.status().value()).isEqualTo(500);
        assertThat(probe.body()).containsEntry("error", "template render failed");
        assertThat(probe.body()).containsKey("message");
    }

    @Test
    void disabledDelayedBranchBypassesToFallbackWithoutDelay() {
        String path = "/disabled-delay-" + UUID.randomUUID();
        MockConfig.ResponseBranch disabledBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        false,
                        null,
                        false,
                        List.of(new MockConfig.QueryRule("a", QueryMatchType.EXACT, "1")),
                        null,
                        null,
                        500,
                        "application/json",
                        null,
                        null,
                        "{\"error\":\"disabled\"}",
                        500,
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
                        "fallback-fast",
                        null,
                null,
                null,
                null);
        postEndpoint("GET", path, List.of(disabledBranch, defaultBranch));

        long start = System.nanoTime();
        Hit hit =
                mockClient().get().uri(uri -> uri.path(path).queryParam("a", "1").build())
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);

        assertThat(elapsedMs).isLessThan(250);
        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("fallback-fast");
    }

    @Test
    void globalFallbackPathReturnsImmediatelyWithoutDelay() {
        repository.findAll().stream()
                .filter(e -> "ANY".equals(e.getMethod()) && "/**".equals(e.getPath()))
                .forEach(repository::delete);
        routeRegistry.rebuild();

        UpdateGlobalSettingsRequest settings =
                new UpdateGlobalSettingsRequest(503, "{\"error\":\"global down\"}", "application/json");
        adminClient().put().uri("/api/settings").body(settings).retrieve().toBodilessEntity();

        String path = "/fallback-no-delay-" + UUID.randomUUID();
        long start = System.nanoTime();
        Hit hit = mockClient().get().uri(path)
                .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        long elapsedMs = NANOSECONDS.toMillis(System.nanoTime() - start);

        assertThat(elapsedMs).isLessThan(250);
        assertThat(hit.status().value()).isEqualTo(503);
        assertThat(hit.body()).isEqualTo("{\"error\":\"global down\"}");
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

    private record HeaderProbe(HttpStatusCode status, HttpHeaders headers, String body) {}

    private record Probe(HttpStatusCode status, Map<String, Object> body) {}

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.TryMatchRequest;
import com.mockboard.admin.dto.TryMatchResponse;
import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.QueryMatchType;
import com.mockboard.repository.MockEndpointRepository;
import com.mockboard.repository.RequestLogRepository;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * RestClient RANDOM_PORT contract for {@code POST /api/endpoints/try-match}
 * (D-01, D-03, D-12, TRY-01/02/03/05). Prefer RestClient over MockMvc (Boot 4 pattern).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TryMatchApiTest {

    private static final int BODY_MAX_BYTES = 64;

    private static int mockPort;

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
        registry.add("mock.matching.request-body-max-bytes", () -> BODY_MAX_BYTES);
        // Isolated mem DB — avoids file-H2 lock when a local server holds data/mockboard.mv.db
        registry.add(
                "spring.datasource.url",
                () -> "jdbc:h2:mem:try-match-"
                        + UUID.randomUUID()
                        + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON");
        registry.add("spring.flyway.placeholders.jsonFormat", () -> "FORMAT JSON");
    }

    @Value("${local.server.port}")
    int port;

    @Autowired
    MockEndpointRepository endpointRepository;

    @Autowired
    RequestLogRepository requestLogRepository;

    private final RestClient client = RestClient.create();

    private String tryMatchUri() {
        return "http://localhost:" + port + "/api/endpoints/try-match";
    }

    private String endpointsBase() {
        return "http://localhost:" + port + "/api/endpoints";
    }

    private RestClient mockClient() {
        return RestClient.create("http://localhost:" + mockPort);
    }

    @Test
    void draftScope_matchingSample_returnsHitWithAttribution() {
        String path = "/try-draft-" + UUID.randomUUID();
        String hitId = "fail-" + UUID.randomUUID();
        String defId = "ok-" + UUID.randomUUID();
        MockConfig config =
                new MockConfig(
                        "draft try-match",
                        List.of(
                                branch(hitId, "失败", false, null, "{\"hit\":true}"),
                                branch(defId, "成功", true, null, "{\"def\":true}")),
                        null,
                        null,
                        null,
                        null,
                        null);

        TryMatchRequest request =
                new TryMatchRequest(
                        new TryMatchRequest.Sample(
                                "POST",
                                path,
                                null,
                                Map.of("content-type", "application/json"),
                                "{\"x\":1}"),
                        "draft",
                        new TryMatchRequest.Draft("POST", path, 5, config),
                        null);

        ResponseEntity<TryMatchResponse> response =
                client.post()
                        .uri(tryMatchUri())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .toEntity(TryMatchResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        TryMatchResponse body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.matched()).isTrue();
        assertThat(body.scopeUsed()).isEqualTo("draft");
        assertThat(body.branchId()).isEqualTo(hitId);
        assertThat(body.attribution()).isNotNull();
        assertThat(body.attribution().scoringNarrative()).isNotBlank();
        // D-02/NEAR-03: evaluate always exposes nearMisses array (may be empty when no runner-ups)
        assertThat(body.nearMisses()).as("nearMisses array on evaluate").isNotNull();
    }

    @Test
    void endpointScope_afterCreate_returnsEndpointScopeUsed() {
        String path = "/try-endpoint-" + UUID.randomUUID();
        String branchId = "main-" + UUID.randomUUID();
        MockConfig config =
                new MockConfig(
                        "saved",
                        List.of(branch(branchId, "main", true, null, "{\"saved\":true}")),
                        null,
                        null,
                        null,
                        null,
                        null);

        ResponseEntity<MockEndpointCreateResponse> created =
                client.post()
                        .uri(endpointsBase())
                        .body(new CreateMockEndpointRequest("GET", path, config, 5, true))
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID endpointId = created.getBody().endpoint().id();

        try {
            TryMatchRequest request =
                    new TryMatchRequest(
                            new TryMatchRequest.Sample("GET", path, null, null, null),
                            "endpoint",
                            null,
                            endpointId);

            ResponseEntity<TryMatchResponse> response =
                    client.post()
                            .uri(tryMatchUri())
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(request)
                            .retrieve()
                            .toEntity(TryMatchResponse.class);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            TryMatchResponse body = response.getBody();
            assertThat(body).isNotNull();
            assertThat(body.matched()).isTrue();
            assertThat(body.scopeUsed()).isEqualTo("endpoint");
            assertThat(body.endpointId()).isEqualTo(endpointId);
            assertThat(body.branchId()).isEqualTo(branchId);
            assertThat(body.attribution()).isNotNull();
        } finally {
            endpointRepository.deleteById(endpointId);
        }
    }

    @Test
    void tryMatch_doesNotWriteRequestLog() {
        String path = "/try-nolog-" + UUID.randomUUID();
        String branchId = "nolog-" + UUID.randomUUID();
        MockConfig config =
                new MockConfig(
                        "nolog",
                        List.of(branch(branchId, "main", true, null, "{\"nolog\":true}")),
                        null,
                        null,
                        null,
                        null,
                        null);

        long before = requestLogRepository.count();

        TryMatchRequest request =
                new TryMatchRequest(
                        new TryMatchRequest.Sample("POST", path, null, null, "{}"),
                        "draft",
                        new TryMatchRequest.Draft("POST", path, 5, config),
                        null);

        ResponseEntity<TryMatchResponse> response =
                client.post()
                        .uri(tryMatchUri())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .toEntity(TryMatchResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().matched()).isTrue();
        assertThat(requestLogRepository.count()).isEqualTo(before);
    }

    @Test
    void dryRunBranchId_matchesMockPlaneHit() {
        String path = "/try-parity-" + UUID.randomUUID();
        String vipId = "vip-" + UUID.randomUUID();
        String defId = "def-" + UUID.randomUUID();
        String vipBody = "{\"tier\":\"vip\"}";
        String defBody = "{\"tier\":\"default\"}";
        MockConfig config =
                new MockConfig(
                        "parity",
                        List.of(
                                branch(
                                        vipId,
                                        "vip",
                                        false,
                                        List.of(
                                                new MockConfig.QueryRule(
                                                        "tier", QueryMatchType.EXACT, "vip")),
                                        vipBody),
                                branch(defId, "default", true, null, defBody)),
                        null,
                        null,
                        null,
                        null,
                        null);

        ResponseEntity<MockEndpointCreateResponse> created =
                client.post()
                        .uri(endpointsBase())
                        .body(new CreateMockEndpointRequest("GET", path, config, 5, true))
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID endpointId = created.getBody().endpoint().id();

        try {
            String mockBody =
                    mockClient()
                            .get()
                            .uri(path + "?tier=vip")
                            .exchange((req, res) -> {
                                assertThat(res.getStatusCode().value()).isEqualTo(200);
                                return res.bodyTo(String.class);
                            });
            assertThat(mockBody).isEqualTo(vipBody);

            TryMatchRequest request =
                    new TryMatchRequest(
                            new TryMatchRequest.Sample(
                                    "GET",
                                    path,
                                    Map.of("tier", List.of("vip")),
                                    null,
                                    null),
                            "endpoint",
                            null,
                            endpointId);

            ResponseEntity<TryMatchResponse> dryRun =
                    client.post()
                            .uri(tryMatchUri())
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(request)
                            .retrieve()
                            .toEntity(TryMatchResponse.class);

            assertThat(dryRun.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(dryRun.getBody()).isNotNull();
            assertThat(dryRun.getBody().matched()).isTrue();
            assertThat(dryRun.getBody().branchId()).isEqualTo(vipId);
        } finally {
            endpointRepository.deleteById(endpointId);
        }
    }

    @Test
    void oversizedSampleBody_returns400ProblemDetail() {
        String path = "/try-oversized-" + UUID.randomUUID();
        String oversized = "x".repeat(BODY_MAX_BYTES + 1);
        assertThat(oversized.getBytes(StandardCharsets.UTF_8).length).isGreaterThan(BODY_MAX_BYTES);

        MockConfig config =
                new MockConfig(
                        "oversized",
                        List.of(branch("ok", "main", true, null, "ok")),
                        null,
                        null,
                        null,
                        null,
                        null);

        Map<String, Object> body = new HashMap<>();
        body.put(
                "sample",
                Map.of(
                        "method", "POST",
                        "path", path,
                        "body", oversized));
        body.put("scope", "draft");
        body.put(
                "draft",
                Map.of(
                        "method", "POST",
                        "path", path,
                        "priority", 5,
                        "config", config));

        ResponseEntity<String> response =
                client.post()
                        .uri(tryMatchUri())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PROBLEM_JSON)
                        .body(body)
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .body(new String(res.getBody().readAllBytes())));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("试匹配请求体超过大小限制");
        assertThat(response.getBody()).contains(String.valueOf(BODY_MAX_BYTES));
    }

    @Test
    void missingSampleMethodOrPath_returns400() {
        String path = "/try-missing-" + UUID.randomUUID();
        MockConfig config =
                new MockConfig(
                        "missing",
                        List.of(branch("ok", "main", true, null, "ok")),
                        null,
                        null,
                        null,
                        null,
                        null);

        Map<String, Object> missingMethod = new HashMap<>();
        missingMethod.put("sample", Map.of("method", "", "path", path));
        missingMethod.put("scope", "draft");
        missingMethod.put(
                "draft",
                Map.of("method", "POST", "path", path, "priority", 5, "config", config));

        HttpStatusCode statusMissingMethod =
                client.post()
                        .uri(tryMatchUri())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(missingMethod)
                        .exchange((req, res) -> res.getStatusCode());
        assertThat(statusMissingMethod).isEqualTo(HttpStatus.BAD_REQUEST);

        Map<String, Object> missingPath = new HashMap<>();
        missingPath.put("sample", Map.of("method", "POST", "path", "  "));
        missingPath.put("scope", "draft");
        missingPath.put(
                "draft",
                Map.of("method", "POST", "path", path, "priority", 5, "config", config));

        HttpStatusCode statusMissingPath =
                client.post()
                        .uri(tryMatchUri())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(missingPath)
                        .exchange((req, res) -> res.getStatusCode());
        assertThat(statusMissingPath).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void draftScope_evaluate_exposesNearMissesArrayWithRunnerUps() {
        // NEAR-01/D-02: hit path still returns capped nearMisses for non-winning branches
        String path = "/try-near-" + UUID.randomUUID();
        String winnerId = "win-" + UUID.randomUUID();
        String almostId = "almost-" + UUID.randomUUID();
        String defId = "def-" + UUID.randomUUID();
        MockConfig config =
                new MockConfig(
                        "near-miss smoke",
                        List.of(
                                branch(winnerId, "命中", false, null, "{\"hit\":true}"),
                                branch(
                                        almostId,
                                        "接近",
                                        false,
                                        List.of(new MockConfig.QueryRule(
                                                "status", QueryMatchType.EXACT, "vip")),
                                        "{\"almost\":true}"),
                                branch(defId, "默认", true, null, "{\"def\":true}")),
                        null,
                        null,
                        null,
                        null,
                        null);

        TryMatchRequest request =
                new TryMatchRequest(
                        new TryMatchRequest.Sample(
                                "GET",
                                path,
                                Map.of("status", List.of("guest")),
                                null,
                                null),
                        "draft",
                        new TryMatchRequest.Draft("GET", path, 5, config),
                        null);

        ResponseEntity<TryMatchResponse> response =
                client.post()
                        .uri(tryMatchUri())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .toEntity(TryMatchResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        TryMatchResponse body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.matched()).isTrue();
        assertThat(body.branchId()).isEqualTo(winnerId);
        assertThat(body.nearMisses()).as("nearMisses array present").isNotNull();
        assertThat(body.nearMisses()).isNotEmpty();
        assertThat(body.nearMisses()).hasSizeLessThanOrEqualTo(5);
        assertThat(body.nearMisses())
                .extracting(c -> c.branchId())
                .contains(almostId)
                .doesNotContain(winnerId);
    }

    // --- Phase 22 Wave 0 — live send HTTP stubs (D-02/D-03/D-04/D-10/D-13); enable in 22-02 ---

    @Test
    @Disabled("Phase 22 Wave 0 — enable when POST /try-match/live lands (22-02)")
    void live_confirmMissingOrFalse_returns400ProblemDetail() {
        // D-02 / LIVE-02: confirm missing or false → 400 ProblemDetail
        // Prefer DynamicPropertySource mock.logs.flush-interval-ms=50 when enabled.
        assertThat(400).as("D-02 confirm gate → 400").isEqualTo(400);
        assertThat("ProblemDetail").as("D-02 ProblemDetail body").isNotBlank();
    }

    @Test
    @Disabled("Phase 22 Wave 0 — enable when POST /try-match/live lands (22-02)")
    void live_draftPayloadOrScopeDraft_returns400ProblemDetail() {
        // D-04 / LIVE-02: draft payload and/or scope=draft → 400 ProblemDetail (mandatory)
        assertThat(400).as("D-04 draft/scope reject → 400").isEqualTo(400);
        assertThat("draft").as("D-04 saved registry only").isEqualTo("draft");
    }

    @Test
    @Disabled("Phase 22 Wave 0 — enable when POST /try-match/live lands (22-02)")
    void confirmedLive_writesRequestLogRow() {
        // LIVE-03: confirm:true live → request_log row (poll async writer; flush-interval-ms=50)
        assertThat("request_log").as("LIVE-03 live writes call log").isNotBlank();
    }

    @Test
    @Disabled("Phase 22 Wave 0 — enable when POST /try-match/live lands (22-02)")
    void confirmedLive_withDelayOrFaultUnderTimeout_writesLogAndOrSurfacesFaultStatus() {
        // LIVE-03 optional: cheap delay/fault under timeout → log and/or fault status
        assertThat("delayOrFault").as("LIVE-03 optional delay/fault under live").isNotBlank();
    }

    @Test
    @Disabled("Phase 22 Wave 0 — enable when POST /try-match/live lands (22-02)")
    void evaluatePost_stillLeavesRequestLogCountUnchanged() {
        // LIVE-04 / D-03: evaluate POST still dry — requestLogRepository.count unchanged
        // Existing tryMatch_doesNotWriteRequestLog remains the green regression; this stub
        // names the LIVE-04 contract for the live-wave verify matrix.
        assertThat("evaluate-dry").as("LIVE-04 evaluate never writes request_log").isNotBlank();
    }

    @Test
    @Disabled("Phase 22 Wave 0 — enable when POST /try-match/live lands (22-02)")
    void afterSave_evaluateBranchId_equalsLiveLogBranchId_equalsMockPortHit() {
        // D-10 / LIVE-03: after save, evaluate branchId ≡ live-polled log branchId ≡ mock-port hit
        assertThat("branchId-parity").as("D-10 evaluate ≡ live log ≡ mock.port").isNotBlank();
    }

    private static MockConfig.ResponseBranch branch(
            String id,
            String name,
            boolean isDefault,
            List<MockConfig.QueryRule> queryRules,
            String body) {
        return new MockConfig.ResponseBranch(
                id,
                name,
                true,
                null,
                isDefault,
                queryRules,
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

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

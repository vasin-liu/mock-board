package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.TryMatchLiveResponse;
import com.mockboard.admin.dto.TryMatchRequest;
import com.mockboard.admin.dto.TryMatchResponse;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.RequestLog;
import com.mockboard.engine.matching.QueryMatchType;
import com.mockboard.repository.MockEndpointRepository;
import com.mockboard.repository.RequestLogRepository;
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
        // Speed async request_log flush for confirmed-live assertions (LIVE-03)
        registry.add("mock.logs.flush-interval-ms", () -> 50);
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

    private String tryMatchLiveUri() {
        return "http://localhost:" + port + "/api/endpoints/try-match/live";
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
                                "{\"x\":1}",
                                null),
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
                            new TryMatchRequest.Sample("GET", path, null, null, null, null),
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
                        new TryMatchRequest.Sample("POST", path, null, null, "{}", null),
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

    // --- Phase 22 confirmed live send (D-02/D-03/D-04/D-10/D-13) ---

    @Test
    void live_confirmMissingOrFalse_returns400ProblemDetail() {
        Map<String, Object> missingConfirm = new HashMap<>();
        missingConfirm.put(
                "sample", Map.of("method", "GET", "path", "/live-confirm-" + UUID.randomUUID()));

        ResponseEntity<String> missing =
                client.post()
                        .uri(tryMatchLiveUri())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PROBLEM_JSON)
                        .body(missingConfirm)
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .contentType(
                                                        res.getHeaders().getContentType() != null
                                                                ? res.getHeaders().getContentType()
                                                                : MediaType.APPLICATION_PROBLEM_JSON)
                                                .body(new String(res.getBody().readAllBytes())));

        assertThat(missing.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(missing.getBody()).contains("confirm");
        assertThat(missing.getBody()).contains("真发");

        Map<String, Object> falseConfirm = new HashMap<>();
        falseConfirm.put("confirm", false);
        falseConfirm.put(
                "sample", Map.of("method", "GET", "path", "/live-confirm-false-" + UUID.randomUUID()));

        ResponseEntity<String> falsy =
                client.post()
                        .uri(tryMatchLiveUri())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PROBLEM_JSON)
                        .body(falseConfirm)
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .body(new String(res.getBody().readAllBytes())));

        assertThat(falsy.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(falsy.getBody()).contains("confirm");
        assertThat(falsy.getBody()).contains("真发");
    }

    @Test
    void live_draftPayloadOrScopeDraft_returns400ProblemDetail() {
        Map<String, Object> withDraft = new HashMap<>();
        withDraft.put("confirm", true);
        withDraft.put("sample", Map.of("method", "GET", "path", "/live-draft-" + UUID.randomUUID()));
        withDraft.put("draft", Map.of("method", "GET", "path", "/x", "priority", 5));

        ResponseEntity<String> draftRejected =
                client.post()
                        .uri(tryMatchLiveUri())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PROBLEM_JSON)
                        .body(withDraft)
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .body(new String(res.getBody().readAllBytes())));

        assertThat(draftRejected.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(draftRejected.getBody()).contains("草稿");

        Map<String, Object> withScope = new HashMap<>();
        withScope.put("confirm", true);
        withScope.put("scope", "draft");
        withScope.put("sample", Map.of("method", "GET", "path", "/live-scope-" + UUID.randomUUID()));

        ResponseEntity<String> scopeRejected =
                client.post()
                        .uri(tryMatchLiveUri())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PROBLEM_JSON)
                        .body(withScope)
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .body(new String(res.getBody().readAllBytes())));

        assertThat(scopeRejected.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(scopeRejected.getBody()).contains("草稿");
    }

    @Test
    void confirmedLive_writesRequestLogRow() throws InterruptedException {
        String path = "/live-log-" + UUID.randomUUID();
        String branchId = "live-" + UUID.randomUUID();
        MockConfig config =
                new MockConfig(
                        "live-log",
                        List.of(branch(branchId, "main", true, null, "{\"live\":true}")),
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
            long before = requestLogRepository.count();
            Map<String, Object> liveBody = new HashMap<>();
            liveBody.put("confirm", true);
            liveBody.put("sample", Map.of("method", "GET", "path", path));
            liveBody.put("timeoutMs", 5000);

            ResponseEntity<TryMatchLiveResponse> live =
                    client.post()
                            .uri(tryMatchLiveUri())
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(liveBody)
                            .retrieve()
                            .toEntity(TryMatchLiveResponse.class);

            assertThat(live.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(live.getBody()).isNotNull();
            assertThat(live.getBody().status()).isEqualTo(200);
            assertThat(live.getBody().bodyPreview()).contains("live");

            RequestLog saved = waitForPersistedLog(path, 2_000);
            assertThat(requestLogRepository.count()).isGreaterThan(before);
            assertThat(saved.getBranchId()).isEqualTo(branchId);
        } finally {
            endpointRepository.deleteById(endpointId);
        }
    }

    @Test
    void confirmedLive_withDelayOrFaultUnderTimeout_writesLogAndOrSurfacesFaultStatus()
            throws InterruptedException {
        String path = "/live-fault-" + UUID.randomUUID();
        String branchId = "fault-" + UUID.randomUUID();
        MockConfig config =
                new MockConfig(
                        "live-fault",
                        List.of(
                                branchWithDelayAndStatus(
                                        branchId, "faulty", true, null, "{\"down\":true}", 150, 503)),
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
            Map<String, Object> liveBody = new HashMap<>();
            liveBody.put("confirm", true);
            liveBody.put("sample", Map.of("method", "GET", "path", path));
            liveBody.put("timeoutMs", 5000);

            ResponseEntity<TryMatchLiveResponse> live =
                    client.post()
                            .uri(tryMatchLiveUri())
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(liveBody)
                            .retrieve()
                            .toEntity(TryMatchLiveResponse.class);

            assertThat(live.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(live.getBody()).isNotNull();
            assertThat(live.getBody().status()).as("LIVE-03 fault status echoed").isEqualTo(503);
            assertThat(live.getBody().bodyPreview()).contains("down");

            RequestLog saved = waitForPersistedLog(path, 2_000);
            assertThat(saved.getBranchId()).isEqualTo(branchId);
            assertThat(saved.getStatusCode()).isEqualTo(503);
        } finally {
            endpointRepository.deleteById(endpointId);
        }
    }

    @Test
    void evaluatePost_stillLeavesRequestLogCountUnchanged() {
        // LIVE-04 / D-03 named regression alongside tryMatch_doesNotWriteRequestLog
        String path = "/try-eval-dry-" + UUID.randomUUID();
        String branchId = "dry-" + UUID.randomUUID();
        MockConfig config =
                new MockConfig(
                        "eval-dry",
                        List.of(branch(branchId, "main", true, null, "{\"dry\":true}")),
                        null,
                        null,
                        null,
                        null,
                        null);

        long before = requestLogRepository.count();

        TryMatchRequest request =
                new TryMatchRequest(
                        new TryMatchRequest.Sample("POST", path, null, null, "{}", null),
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
        assertThat(requestLogRepository.count())
                .as("LIVE-04 evaluate never writes request_log")
                .isEqualTo(before);
    }

    @Test
    void afterSave_evaluateBranchId_equalsLiveLogBranchId_equalsMockPortHit()
            throws InterruptedException {
        String path = "/try-live-parity-" + UUID.randomUUID();
        String vipId = "vip-" + UUID.randomUUID();
        String defId = "def-" + UUID.randomUUID();
        String vipBody = "{\"tier\":\"vip\"}";
        String defBody = "{\"tier\":\"default\"}";
        MockConfig config =
                new MockConfig(
                        "live-parity",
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
                            .exchange(
                                    (req, res) -> {
                                        assertThat(res.getStatusCode().value()).isEqualTo(200);
                                        return res.bodyTo(String.class);
                                    });
            assertThat(mockBody).isEqualTo(vipBody);

            TryMatchRequest evaluateRequest =
                    new TryMatchRequest(
                            new TryMatchRequest.Sample(
                                    "GET", path, Map.of("tier", List.of("vip")), null, null, null),
                            "endpoint",
                            null,
                            endpointId);

            ResponseEntity<TryMatchResponse> dryRun =
                    client.post()
                            .uri(tryMatchUri())
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(evaluateRequest)
                            .retrieve()
                            .toEntity(TryMatchResponse.class);

            assertThat(dryRun.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(dryRun.getBody()).isNotNull();
            assertThat(dryRun.getBody().branchId()).isEqualTo(vipId);

            Map<String, Object> liveBody = new HashMap<>();
            liveBody.put("confirm", true);
            liveBody.put(
                    "sample",
                    Map.of(
                            "method",
                            "GET",
                            "path",
                            path,
                            "query",
                            Map.of("tier", List.of("vip"))));
            liveBody.put("timeoutMs", 5000);

            ResponseEntity<TryMatchLiveResponse> live =
                    client.post()
                            .uri(tryMatchLiveUri())
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(liveBody)
                            .retrieve()
                            .toEntity(TryMatchLiveResponse.class);

            assertThat(live.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(live.getBody()).isNotNull();
            assertThat(live.getBody().status()).isEqualTo(200);
            assertThat(live.getBody().bodyPreview()).isEqualTo(vipBody);

            RequestLog saved = waitForPersistedLog(path, 2_000);
            assertThat(saved.getBranchId())
                    .as("D-10 evaluate ≡ live log ≡ mock.port")
                    .isEqualTo(vipId)
                    .isEqualTo(dryRun.getBody().branchId());
        } finally {
            endpointRepository.deleteById(endpointId);
        }
    }

    private static MockConfig.ResponseBranch branch(
            String id,
            String name,
            boolean isDefault,
            List<MockConfig.QueryRule> queryRules,
            String body) {
        return branchWithDelayAndStatus(id, name, isDefault, queryRules, body, null, 200);
    }

    private static MockConfig.ResponseBranch branchWithDelayAndStatus(
            String id,
            String name,
            boolean isDefault,
            List<MockConfig.QueryRule> queryRules,
            String body,
            Integer delayMs,
            int statusCode) {
        return new MockConfig.ResponseBranch(
                id,
                name,
                true,
                null,
                isDefault,
                queryRules,
                null,
                null,
                statusCode,
                "application/json",
                null,
                null,
                body,
                delayMs,
                null,
                null,
                null);
    }

    private RequestLog waitForPersistedLog(String path, long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            List<RequestLog> rows =
                    requestLogRepository.findAll().stream()
                            .filter(log -> path.equals(log.getNormalizedPath()))
                            .toList();
            if (!rows.isEmpty()) {
                return rows.getFirst();
            }
            Thread.sleep(50);
        }
        throw new AssertionError("No persisted log for path=" + path + " within " + timeoutMs + "ms");
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

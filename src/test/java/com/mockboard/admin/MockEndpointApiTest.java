package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.MockEndpointResponse;
import com.mockboard.admin.dto.PatchEndpointEnabledRequest;
import com.mockboard.admin.dto.UpdateMockEndpointRequest;
import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.QueryMatchType;
import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.repository.GlobalSettingsRepository;
import com.mockboard.repository.MockEndpointRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Drives the {@code /api/endpoints} admin slice over a real HTTP stack (RANDOM_PORT) so Bean
 * Validation, Jackson (de)serialization and the persistence seam are all exercised end-to-end.
 * RestClient is used instead of MockMvc/TestRestTemplate — Boot 4 relocated both autoconfig
 * modules, and a real-port client matches how 01-04's ProblemDetail responses will be observed.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MockEndpointApiTest {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP =
            new ParameterizedTypeReference<>() {
            };

    private static int mockPort;

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }

    @Value("${local.server.port}")
    int port;

    @Autowired
    MockEndpointRepository repository;

    @Autowired
    RouteRegistry routeRegistry;

    @Autowired
    GlobalSettingsRepository globalSettingsRepository;

    private final RestClient client = RestClient.create();

    private String base() {
        return "http://localhost:" + port + "/api/endpoints";
    }

    private RestClient mockClient() {
        return RestClient.create("http://localhost:" + mockPort);
    }

    @Test
    void listReturnsFlywaySeed() {
        ResponseEntity<MockEndpointResponse[]> response =
                client.get().uri(base()).retrieve().toEntity(MockEndpointResponse[].class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody())
                .anyMatch(e -> e.method().equals("GET") && e.path().equals("/hello"));
    }

    @Test
    void postCreatesEndpointAndIncrementsCount() {
        int before = listEndpoints().length;

        // Unique path per run: the H2 file DB persists across runs, so a fixed path would
        // accumulate rows and skew the count assertion on repeated suite execution.
        CreateMockEndpointRequest request = new CreateMockEndpointRequest(
                "POST", "/orders-" + UUID.randomUUID(), new MockConfig("created via api"), 3, true);
        ResponseEntity<MockEndpointCreateResponse> created =
                client.post().uri(base()).body(request).retrieve().toEntity(MockEndpointCreateResponse.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).isNotNull();
        assertThat(created.getBody().endpoint()).isNotNull();
        assertThat(created.getBody().endpoint().id()).isNotNull();
        assertThat(created.getHeaders().getLocation()).isNotNull();

        assertThat(listEndpoints().length).isEqualTo(before + 1);
    }

    @Test
    void postWithBlankMethodIsRejected() {
        CreateMockEndpointRequest invalid = new CreateMockEndpointRequest(
                "", "/missing-method", new MockConfig("x"), null, null);

        HttpStatusCode status = client.post().uri(base()).body(invalid)
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void postPersistsBodyAndContentType() {
        String path = "/persist-" + UUID.randomUUID();
        MockConfig config = new MockConfig(null, "{\"ok\":true}", "application/json");
        CreateMockEndpointRequest request =
                new CreateMockEndpointRequest("GET", path, config, null, true);

        ResponseEntity<MockEndpointCreateResponse> created =
                client.post().uri(base()).body(request).retrieve().toEntity(MockEndpointCreateResponse.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).isNotNull();
        assertThat(created.getBody().endpoint().config().body()).isEqualTo("{\"ok\":true}");
        assertThat(created.getBody().endpoint().config().contentType()).isEqualTo("application/json");
    }

    @Test
    void duplicateMethodAndPathReturnsWarningHint() {
        String path = "/dup-warn-" + UUID.randomUUID();
        CreateMockEndpointRequest request =
                new CreateMockEndpointRequest("POST", path, new MockConfig("dup"), null, true);

        ResponseEntity<MockEndpointCreateResponse> first =
                client.post().uri(base()).body(request).retrieve().toEntity(MockEndpointCreateResponse.class);
        ResponseEntity<MockEndpointCreateResponse> second =
                client.post().uri(base()).body(request).retrieve().toEntity(MockEndpointCreateResponse.class);

        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(first.getBody().warnings().duplicateMethodPath()).isFalse();
        assertThat(second.getBody().warnings().duplicateMethodPath()).isTrue();
    }

    @Test
    void invalidPathPatternReturns400() {
        CreateMockEndpointRequest invalid = new CreateMockEndpointRequest(
                "GET", "/users/{unclosed", new MockConfig("bad"), null, true);

        HttpStatusCode status = client.post().uri(base()).body(invalid)
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void listIncludesPathType() {
        String path = "/users/" + UUID.randomUUID();
        CreateMockEndpointRequest request =
                new CreateMockEndpointRequest("GET", path, new MockConfig("typed"), null, true);
        client.post().uri(base()).body(request).retrieve().toBodilessEntity();

        MockEndpointResponse[] endpoints = listEndpoints();
        assertThat(endpoints).anyMatch(e -> path.equals(e.path()) && "EXACT".equals(e.pathType()));
    }

    @Test
    void paramPathTypeIsClassified() {
        String path = "/pets/{petId}-" + UUID.randomUUID();
        CreateMockEndpointRequest request =
                new CreateMockEndpointRequest("GET", path, new MockConfig("param"), null, true);
        client.post().uri(base()).body(request).retrieve().toBodilessEntity();

        MockEndpointResponse[] endpoints = listEndpoints();
        assertThat(endpoints).anyMatch(e -> path.equals(e.path()) && "PARAM".equals(e.pathType()));
    }

    @Test
    void duplicateMethodAndPathIsAllowed() {
        String path = "/dup-" + UUID.randomUUID();
        CreateMockEndpointRequest request =
                new CreateMockEndpointRequest("POST", path, new MockConfig("dup"), null, true);

        HttpStatusCode first = client.post().uri(base()).body(request)
                .exchange((req, res) -> res.getStatusCode());
        HttpStatusCode second = client.post().uri(base()).body(request)
                .exchange((req, res) -> res.getStatusCode());

        assertThat(first).isEqualTo(HttpStatus.CREATED);
        assertThat(second).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void postWithAnyMethodIsAccepted() {
        String path = "/any-" + UUID.randomUUID();
        CreateMockEndpointRequest request =
                new CreateMockEndpointRequest("ANY", path, new MockConfig("any method"), null, true);

        HttpStatusCode status = client.post().uri(base()).body(request)
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void postWithInvalidMethodIsRejected() {
        CreateMockEndpointRequest invalid = new CreateMockEndpointRequest(
                "FETCH", "/invalid-method", new MockConfig("x"), null, null);

        HttpStatusCode status = client.post().uri(base()).body(invalid)
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void postWithInvalidContentTypeIsRejected() {
        MockConfig badConfig = new MockConfig(null, "{}", "application/json\r\nX: y");
        CreateMockEndpointRequest invalid = new CreateMockEndpointRequest(
                "GET", "/bad-ct-" + UUID.randomUUID(), badConfig, null, null);

        HttpStatusCode status = client.post().uri(base()).body(invalid)
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void getUnknownIdDoesNotReturnOk() {
        HttpStatusCode status = client.get().uri(base() + "/" + UUID.randomUUID())
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status.is2xxSuccessful()).isFalse();
    }

    @Test
    void putUpdatesEndpoint() {
        String path = "/put-update-" + UUID.randomUUID();
        String branchAId = UUID.randomUUID().toString();
        String branchBId = UUID.randomUUID().toString();
        MockConfig createConfig = new MockConfig(
                null,
                List.of(
                        branch("A", branchAId, true, true, null, "{\"from\":\"A\"}"),
                        branch(
                                "B",
                                branchBId,
                                true,
                                false,
                                List.of(new MockConfig.QueryRule("tier", QueryMatchType.EXACT, "vip")),
                                "{\"from\":\"B-old\"}")),
                null,
                null,
                null,
                null,
                null);

        ResponseEntity<MockEndpointCreateResponse> created =
                client.post().uri(base())
                        .body(new CreateMockEndpointRequest("GET", path, createConfig, 5, true))
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        MockEndpointResponse endpoint = created.getBody().endpoint();

        MockConfig updatedConfig = new MockConfig(
                null,
                List.of(
                        branch("A", branchAId, true, true, null, "{\"from\":\"A\"}"),
                        branch(
                                "B",
                                branchBId,
                                true,
                                false,
                                List.of(new MockConfig.QueryRule("tier", QueryMatchType.EXACT, "vip")),
                                "{\"from\":\"B-new\"}")),
                null,
                null,
                null,
                null,
                null);
        UpdateMockEndpointRequest update = new UpdateMockEndpointRequest(
                "GET", path, updatedConfig, 5, true, endpoint.version());

        ResponseEntity<MockEndpointResponse> updated =
                client.put().uri(base() + "/" + endpoint.id())
                        .body(update)
                        .retrieve()
                        .toEntity(MockEndpointResponse.class);

        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(updated.getBody().config().responses().stream()
                        .filter(b -> branchBId.equals(b.id()))
                        .findFirst()
                        .orElseThrow()
                        .body())
                .isEqualTo("{\"from\":\"B-new\"}");

        Hit hit = mockClient().get().uri(path + "?tier=vip")
                .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("{\"from\":\"B-new\"}");
    }

    @Test
    void putConflictReturns409() {
        String path = "/put-conflict-" + UUID.randomUUID();
        ResponseEntity<MockEndpointCreateResponse> created =
                client.post().uri(base())
                        .body(new CreateMockEndpointRequest(
                                "GET", path, new MockConfig("conflict"), null, true))
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);

        MockEndpointResponse endpoint = created.getBody().endpoint();
        long staleVersion = 0L;

        UpdateMockEndpointRequest successfulUpdate = new UpdateMockEndpointRequest(
                "GET", path, new MockConfig("conflict v2"), null, true, endpoint.version());
        client.put().uri(base() + "/" + endpoint.id())
                .body(successfulUpdate)
                .retrieve()
                .toBodilessEntity();

        ResponseEntity<String> conflict = client.put()
                .uri(base() + "/" + endpoint.id())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_PROBLEM_JSON)
                .body(new UpdateMockEndpointRequest(
                        "GET", path, new MockConfig("conflict v3"), null, true, staleVersion))
                .exchange((req, res) -> ResponseEntity
                        .status(res.getStatusCode())
                        .headers(res.getHeaders())
                        .body(new String(res.getBody().readAllBytes())));

        assertThat(conflict.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(conflict.getBody()).contains("\"code\":\"VERSION_CONFLICT\"");
    }

    @Test
    void deleteEndpoint() {
        prepareDefaultMockMissFallback();
        String path = "/delete-me-" + UUID.randomUUID();
        ResponseEntity<MockEndpointCreateResponse> created =
                client.post().uri(base())
                        .body(new CreateMockEndpointRequest(
                                "GET", path, new MockConfig(null, "{\"gone\":true}", "application/json"), null, true))
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);

        UUID id = created.getBody().endpoint().id();

        Hit beforeDelete = mockClient().get().uri(path)
                .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(beforeDelete.status().value()).isEqualTo(200);
        assertThat(beforeDelete.body()).isEqualTo("{\"gone\":true}");

        HttpStatusCode deleteStatus = client.delete().uri(base() + "/" + id)
                .exchange((req, res) -> res.getStatusCode());
        assertThat(deleteStatus).isEqualTo(HttpStatus.NO_CONTENT);

        Probe afterDelete = mockClient().get().uri(path)
                .exchange((req, res) -> new Probe(res.getStatusCode(), res.bodyTo(JSON_MAP)));
        assertThat(afterDelete.status().value()).isEqualTo(404);
        assertThat(afterDelete.body()).containsEntry("error", "no mock matched");

        HttpStatusCode adminGet = client.get().uri(base() + "/" + id)
                .exchange((req, res) -> res.getStatusCode());
        assertThat(adminGet).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void patchEnabled() {
        prepareDefaultMockMissFallback();
        String path = "/patch-enabled-" + UUID.randomUUID();
        ResponseEntity<MockEndpointCreateResponse> created =
                client.post().uri(base())
                        .body(new CreateMockEndpointRequest(
                                "GET", path, new MockConfig(null, "{\"enabled\":true}", "application/json"), null, true))
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);

        UUID id = created.getBody().endpoint().id();

        Hit enabledHit = mockClient().get().uri(path)
                .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(enabledHit.status().value()).isEqualTo(200);

        ResponseEntity<MockEndpointResponse> disabled = client.patch()
                .uri(base() + "/" + id)
                .body(new PatchEndpointEnabledRequest(false))
                .retrieve()
                .toEntity(MockEndpointResponse.class);
        assertThat(disabled.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(disabled.getBody().enabled()).isFalse();

        Probe disabledHit = mockClient().get().uri(path)
                .exchange((req, res) -> new Probe(res.getStatusCode(), res.bodyTo(JSON_MAP)));
        assertThat(disabledHit.status().value()).isEqualTo(404);
        assertThat(disabledHit.body()).containsEntry("error", "no mock matched");

        ResponseEntity<MockEndpointResponse> reenabled = client.patch()
                .uri(base() + "/" + id)
                .body(new PatchEndpointEnabledRequest(true))
                .retrieve()
                .toEntity(MockEndpointResponse.class);
        assertThat(reenabled.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reenabled.getBody().enabled()).isTrue();

        Hit enabledAgain = mockClient().get().uri(path)
                .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(enabledAgain.status().value()).isEqualTo(200);
        assertThat(enabledAgain.body()).isEqualTo("{\"enabled\":true}");
    }

    @Test
    void putRequiresExactlyOneDefault() {
        String path = "/two-defaults-" + UUID.randomUUID();
        String branchAId = UUID.randomUUID().toString();
        String branchBId = UUID.randomUUID().toString();
        ResponseEntity<MockEndpointCreateResponse> created =
                client.post().uri(base())
                        .body(new CreateMockEndpointRequest(
                                "GET", path, new MockConfig("single default"), null, true))
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);

        MockEndpointResponse endpoint = created.getBody().endpoint();
        MockConfig invalidConfig = new MockConfig(
                null,
                List.of(
                        branch("A", branchAId, true, true, null, "{\"a\":1}"),
                        branch("B", branchBId, true, true, null, "{\"b\":1}")),
                null,
                null,
                null,
                null,
                null);

        HttpStatusCode status = client.put().uri(base() + "/" + endpoint.id())
                .body(new UpdateMockEndpointRequest("GET", path, invalidConfig, null, true, endpoint.version()))
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void postWithZeroDefaultBranchesIsRejected() {
        String path = "/zero-defaults-" + UUID.randomUUID();
        String branchAId = UUID.randomUUID().toString();
        String branchBId = UUID.randomUUID().toString();
        MockConfig invalidConfig = new MockConfig(
                null,
                List.of(
                        branch("A", branchAId, true, false, null, "{\"a\":1}"),
                        branch("B", branchBId, true, false, null, "{\"b\":1}")),
                null,
                null,
                null,
                null,
                null);

        HttpStatusCode status = client.post().uri(base())
                .body(new CreateMockEndpointRequest("GET", path, invalidConfig, null, true))
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsDuplicateHeaderLines() {
        String path = "/dup-headers-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        List<MockConfig.ResponseHeader> duplicateHeaders =
                List.of(
                        new MockConfig.ResponseHeader("X", "1"),
                        new MockConfig.ResponseHeader("X", "1"));
        MockConfig invalidConfig = new MockConfig(
                null,
                List.of(branch("main", branchId, true, true, null, null, duplicateHeaders, 200, "ok")),
                null,
                null,
                null,
                null,
                null);

        HttpStatusCode status = client.post().uri(base())
                .body(new CreateMockEndpointRequest("GET", path, invalidConfig, null, true))
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void allowsDuplicateHeaderNames() {
        prepareDefaultMockMissFallback();
        String path = "/multi-set-cookie-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        List<MockConfig.ResponseHeader> headers =
                List.of(
                        new MockConfig.ResponseHeader("Set-Cookie", "sid=1"),
                        new MockConfig.ResponseHeader("Set-Cookie", "sid=2"));
        MockConfig config = new MockConfig(
                null,
                List.of(branch("main", branchId, true, true, null, null, headers, 200, "ok")),
                null,
                null,
                null,
                null,
                null);

        ResponseEntity<MockEndpointCreateResponse> created =
                client.post().uri(base())
                        .body(new CreateMockEndpointRequest("GET", path, config, null, true))
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        HeaderProbe probe =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new HeaderProbe(res.getStatusCode(), res.getHeaders()));

        assertThat(probe.status().value()).isEqualTo(200);
        assertThat(probe.headers().get("Set-Cookie")).containsExactly("sid=1", "sid=2");
    }

    @Test
    void rejectsInvalidStatusCode() {
        String path = "/bad-status-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();

        HttpStatusCode tooLow = client.post().uri(base())
                .body(new CreateMockEndpointRequest(
                        "GET",
                        path + "-low",
                        new MockConfig(
                                null,
                                List.of(branch("main", branchId, true, true, null, null, null, 99, "x")),
                                null,
                                null,
                                null,
                                null,
                                null),
                        null,
                        true))
                .exchange((req, res) -> res.getStatusCode());
        assertThat(tooLow).isEqualTo(HttpStatus.BAD_REQUEST);

        HttpStatusCode tooHigh = client.post().uri(base())
                .body(new CreateMockEndpointRequest(
                        "GET",
                        path + "-high",
                        new MockConfig(
                                null,
                                List.of(
                                        branch(
                                                "main",
                                                UUID.randomUUID().toString(),
                                                true,
                                                true,
                                                null,
                                                null,
                                                null,
                                                600,
                                                "x")),
                                null,
                                null,
                                null,
                                null,
                                null),
                        null,
                        true))
                .exchange((req, res) -> res.getStatusCode());
        assertThat(tooHigh).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void acceptsStatus204WithBody() {
        String path = "/204-body-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        MockConfig config = new MockConfig(
                null,
                List.of(
                        branch(
                                "main",
                                branchId,
                                true,
                                true,
                                null,
                                null,
                                null,
                                204,
                                "{\"still\":\"here\"}")),
                null,
                null,
                null,
                null,
                null);

        HttpStatusCode status = client.post().uri(base())
                .body(new CreateMockEndpointRequest("GET", path, config, null, true))
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void rejectsHeaderNameWithCrlfInjection() {
        String path = "/crlf-header-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        List<MockConfig.ResponseHeader> headers =
                List.of(new MockConfig.ResponseHeader("X-Bad\r\nInject: evil", "value"));
        MockConfig invalidConfig = new MockConfig(
                null,
                List.of(branch("main", branchId, true, true, null, null, headers, 200, "ok")),
                null,
                null,
                null,
                null,
                null);

        HttpStatusCode status = client.post().uri(base())
                .body(new CreateMockEndpointRequest("GET", path, invalidConfig, null, true))
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsDangerousScript() {
        String path = "/dangerous-script-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        MockConfig invalidConfig =
                new MockConfig(
                        null,
                        List.of(
                                new MockConfig.ResponseBranch(
                                        branchId,
                                        "main",
                                        true,
                                        null,
                                        true,
                                        null,
                                        null,
                                        null,
                                        200,
                                        "application/json",
                                        null,
                                        MockConfig.BodyMode.SCRIPT,
                                        "var rt = Java.type('java.lang.Runtime'); return { body: 'pwned' };",
                                        null,
                null,
                null,
                null)),
                        null,
                        null,
                        null,
                        null,
                        null);

        ResponseEntity<String> response =
                client.post()
                        .uri(base())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PROBLEM_JSON)
                        .body(new CreateMockEndpointRequest("GET", path, invalidConfig, null, true))
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .body(new String(res.getBody().readAllBytes())));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("\"branchId\":\"" + branchId + "\"");
    }

    @Test
    void rejectsInvalidScriptSyntax() {
        String path = "/invalid-script-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        MockConfig invalidConfig =
                new MockConfig(
                        null,
                        List.of(
                                new MockConfig.ResponseBranch(
                                        branchId,
                                        "main",
                                        true,
                                        null,
                                        true,
                                        null,
                                        null,
                                        null,
                                        200,
                                        "application/json",
                                        null,
                                        MockConfig.BodyMode.SCRIPT,
                                        "return { status: 201, body: ",
                                        null,
                null,
                null,
                null)),
                        null,
                        null,
                        null,
                        null,
                        null);

        ResponseEntity<String> response =
                client.post()
                        .uri(base())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PROBLEM_JSON)
                        .body(new CreateMockEndpointRequest("GET", path, invalidConfig, null, true))
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .body(new String(res.getBody().readAllBytes())));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("\"branchId\":\"" + branchId + "\"");
    }

    @Test
    void scriptModeRoundTrip() {
        prepareDefaultMockMissFallback();
        String path = "/script-roundtrip-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        MockConfig config =
                new MockConfig(
                        null,
                        List.of(
                                new MockConfig.ResponseBranch(
                                        branchId,
                                        "main",
                                        true,
                                        null,
                                        true,
                                        null,
                                        null,
                                        null,
                                        200,
                                        "application/json",
                                        null,
                                        MockConfig.BodyMode.SCRIPT,
                                        "return { status: 201, headers: { 'X-Custom': '1' }, body: { ok: true } };",
                                        null,
                null,
                null,
                null)),
                        null,
                        null,
                        null,
                        null,
                        null);

        ResponseEntity<MockEndpointCreateResponse> created =
                client.post()
                        .uri(base())
                        .body(new CreateMockEndpointRequest("GET", path, config, null, true))
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody().endpoint().config().responses().getFirst().bodyMode())
                .isEqualTo(MockConfig.BodyMode.SCRIPT);

        HeaderProbe probe =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new HeaderProbe(res.getStatusCode(), res.getHeaders()));

        assertThat(probe.status().value()).isEqualTo(201);
        assertThat(probe.headers().getFirst("X-Custom")).isEqualTo("1");
    }

    @Test
    void invalidTemplateReturns400WithBranchId() {
        String path = "/invalid-template-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        MockConfig invalidConfig =
                new MockConfig(
                        null,
                        List.of(
                                new MockConfig.ResponseBranch(
                                        branchId,
                                        "main",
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
                                        "{{#if x}}y{{/if}}",
                                        null,
                null,
                null,
                null)),
                        null,
                        null,
                        null,
                        null,
                        null);

        ResponseEntity<String> response =
                client.post()
                        .uri(base())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PROBLEM_JSON)
                        .body(new CreateMockEndpointRequest("GET", path, invalidConfig, null, true))
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .body(new String(res.getBody().readAllBytes())));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("\"branchId\":\"" + branchId + "\"");
    }

    @Test
    void rejectsDelayMsZero() {
        String path = "/delay-zero-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        MockConfig invalidConfig =
                new MockConfig(
                        null,
                        List.of(branch("main", branchId, true, true, null, "ok", null, 200, "ok", 0)),
                        null,
                        null,
                        null,
                        null,
                        null);

        HttpStatusCode status = client.post().uri(base())
                .body(new CreateMockEndpointRequest("GET", path, invalidConfig, null, true))
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsDelayMsOverMax() {
        String path = "/delay-over-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        MockConfig invalidConfig =
                new MockConfig(
                        null,
                        List.of(branch("main", branchId, true, true, null, "ok", null, 200, "ok", 60_001)),
                        null,
                        null,
                        null,
                        null,
                        null);

        HttpStatusCode status = client.post().uri(base())
                .body(new CreateMockEndpointRequest("GET", path, invalidConfig, null, true))
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void acceptsNullDelayMs() {
        String path = "/delay-null-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        MockConfig config =
                new MockConfig(
                        null,
                        List.of(branch("main", branchId, true, true, null, "ok", null, 200, "ok", null)),
                        null,
                        null,
                        null,
                        null,
                        null);

        HttpStatusCode status = client.post().uri(base())
                .body(new CreateMockEndpointRequest("GET", path, config, null, true))
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void rejectsTimeoutWithoutDelayMs() {
        Map<String, Object> branch = faultBranchBase();
        branch.put("faultMode", "timeout");
        branch.put("timeoutStyle", "close");
        assertThat(postEndpointRaw(uniquePath("timeout-no-delay"), branch))
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsTimeoutWithoutTimeoutStyle() {
        Map<String, Object> branch = faultBranchBase();
        branch.put("faultMode", "timeout");
        branch.put("delayMs", 500);
        assertThat(postEndpointRaw(uniquePath("timeout-no-style"), branch))
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsTimeoutWithMalformedPreset() {
        Map<String, Object> branch = faultBranchBase();
        branch.put("faultMode", "timeout");
        branch.put("timeoutStyle", "close");
        branch.put("delayMs", 500);
        branch.put("malformedPreset", "truncated_body");
        assertThat(postEndpointRaw(uniquePath("timeout-with-malformed"), branch))
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsConnectionResetWithTimeoutStyle() {
        Map<String, Object> branch = faultBranchBase();
        branch.put("faultMode", "connection_reset");
        branch.put("timeoutStyle", "close");
        assertThat(postEndpointRaw(uniquePath("rst-with-style"), branch))
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsConnectionResetWithMalformedPreset() {
        Map<String, Object> branch = faultBranchBase();
        branch.put("faultMode", "connection_reset");
        branch.put("malformedPreset", "invalid_json");
        assertThat(postEndpointRaw(uniquePath("rst-with-malformed"), branch))
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsMalformedWithoutPreset() {
        Map<String, Object> branch = faultBranchBase();
        branch.put("faultMode", "malformed");
        assertThat(postEndpointRaw(uniquePath("malformed-no-preset"), branch))
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsMalformedWithTimeoutStyle() {
        Map<String, Object> branch = faultBranchBase();
        branch.put("faultMode", "malformed");
        branch.put("malformedPreset", "truncated_body");
        branch.put("timeoutStyle", "gateway");
        assertThat(postEndpointRaw(uniquePath("malformed-with-style"), branch))
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsUnknownFaultMode() {
        Map<String, Object> branch = faultBranchBase();
        branch.put("faultMode", "explode");
        assertThat(postEndpointRaw(uniquePath("unknown-fault"), branch))
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void acceptsTimeoutCloseWithDelayMs() {
        Map<String, Object> branch = faultBranchBase();
        branch.put("faultMode", "timeout");
        branch.put("timeoutStyle", "close");
        branch.put("delayMs", 500);
        assertThat(postEndpointRaw(uniquePath("timeout-ok"), branch)).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void acceptsConnectionResetWithNullDelayMs() {
        Map<String, Object> branch = faultBranchBase();
        branch.put("faultMode", "connection_reset");
        assertThat(postEndpointRaw(uniquePath("rst-ok"), branch)).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void acceptsMalformedTruncatedBody() {
        Map<String, Object> branch = faultBranchBase();
        branch.put("faultMode", "malformed");
        branch.put("malformedPreset", "truncated_body");
        assertThat(postEndpointRaw(uniquePath("malformed-ok"), branch)).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void acceptsOmittedFaultMode() {
        Map<String, Object> branch = faultBranchBase();
        assertThat(postEndpointRaw(uniquePath("no-fault"), branch)).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void invalidFakerProviderReturns400WithBranchId() {
        String path = "/invalid-faker-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        MockConfig invalidConfig =
                new MockConfig(
                        null,
                        List.of(
                                new MockConfig.ResponseBranch(
                                        branchId,
                                        "main",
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
                                        "{\"x\":\"{{faker 'evil.hack'}}\"}",
                                        null,
                null,
                null,
                null)),
                        null,
                        null,
                        null,
                        null,
                        null);

        ResponseEntity<String> response =
                client.post()
                        .uri(base())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PROBLEM_JSON)
                        .body(new CreateMockEndpointRequest("GET", path, invalidConfig, null, true))
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .body(new String(res.getBody().readAllBytes())));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("\"branchId\":\"" + branchId + "\"");
    }

    private MockConfig.ResponseBranch branch(
            String name,
            String id,
            boolean enabled,
            boolean isDefault,
            List<MockConfig.QueryRule> queryRules,
            String body) {
        return branch(name, id, enabled, isDefault, queryRules, body, null, null, body, null);
    }

    private MockConfig.ResponseBranch branch(
            String name,
            String id,
            boolean enabled,
            boolean isDefault,
            List<MockConfig.QueryRule> queryRules,
            String body,
            List<MockConfig.ResponseHeader> headers,
            Integer statusCode,
            String responseBody) {
        return branch(name, id, enabled, isDefault, queryRules, body, headers, statusCode, responseBody, null);
    }

    private MockConfig.ResponseBranch branch(
            String name,
            String id,
            boolean enabled,
            boolean isDefault,
            List<MockConfig.QueryRule> queryRules,
            String body,
            List<MockConfig.ResponseHeader> headers,
            Integer statusCode,
            String responseBody,
            Integer delayMs) {
        return new MockConfig.ResponseBranch(
                id,
                name,
                enabled,
                null,
                isDefault,
                queryRules,
                null,
                null,
                statusCode,
                "application/json",
                headers,
                null,
                responseBody != null ? responseBody : body,
                delayMs,
                null,
                null,
                null);
    }

    private static String uniquePath(String prefix) {
        return "/" + prefix + "-" + UUID.randomUUID();
    }

    private static Map<String, Object> faultBranchBase() {
        Map<String, Object> branch = new LinkedHashMap<>();
        branch.put("id", UUID.randomUUID().toString());
        branch.put("name", "main");
        branch.put("enabled", true);
        branch.put("isDefault", true);
        branch.put("statusCode", 200);
        branch.put("contentType", "application/json");
        branch.put("body", "ok");
        return branch;
    }

    private HttpStatusCode postEndpointRaw(String path, Map<String, Object> branch) {
        Map<String, Object> body = new HashMap<>();
        body.put("method", "GET");
        body.put("path", path);
        body.put("enabled", true);
        body.put("config", Map.of("responses", List.of(branch)));
        return client.post()
                .uri(base())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange((req, res) -> res.getStatusCode());
    }

    private record Hit(HttpStatusCode status, String body) {
    }

    private record HeaderProbe(HttpStatusCode status, HttpHeaders headers) {}

    private record Probe(HttpStatusCode status, Map<String, Object> body) {
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }

    private MockEndpointResponse[] listEndpoints() {
        return client.get().uri(base()).retrieve().toEntity(MockEndpointResponse[].class).getBody();
    }

    /** FallbackDispatchIT pollutes the shared file DB; reset before miss-path assertions. */
    private void prepareDefaultMockMissFallback() {
        repository.findAll().stream()
                .filter(e -> "ANY".equals(e.getMethod()) && "/**".equals(e.getPath()))
                .forEach(repository::delete);
        globalSettingsRepository.findById(1L).ifPresent(settings -> {
            settings.setFallbackStatus(null);
            settings.setFallbackBody(null);
            settings.setFallbackContentType(null);
            globalSettingsRepository.save(settings);
        });
        routeRegistry.rebuild();
    }
}

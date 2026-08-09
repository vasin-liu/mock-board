package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.MockEndpointResponse;
import com.mockboard.admin.dto.UpdateGlobalSettingsRequest;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.RequestLog;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.MultipartFieldOp;
import com.mockboard.logging.LogOutcome;
import com.mockboard.repository.RequestLogRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Admin IMEX API tests (D-18). Export (11-04), preview (11-05), import commit (11-06).
 *
 * <p><b>Seed UUID for conflict fixtures:</b> {@code 11111111-1111-4111-8111-111111111111} —
 * {@code conflict-id.json} uses this id; {@link #previewConflicts} substitutes the seeded local
 * endpoint UUID into the fixture so ID conflict detection is exercised without assigned-id
 * persistence. Seed path/method for PATH_METHOD conflict: {@code GET /imex/seed-conflict}
 * (see {@code conflict-path-method.json}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ImportExportApiTest {

    /** Canonical id in {@code conflict-id.json}; replaced at runtime with a seeded local UUID. */
    static final UUID CONFLICT_ID_SEED = UUID.fromString("11111111-1111-4111-8111-111111111111");

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP =
            new ParameterizedTypeReference<>() {
            };

    private static int mockPort;

    /** Stable mem URL (D-11): supplier must return the same JDBC URL every call. */
    private static final String H2_MEM_URL =
            "jdbc:h2:mem:imex_wipe;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON";

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
        // D-11 / ENV-H2-FILE: REPLACE wipe must not mutate shared ./data/mockboard (seed tests).
        registry.add("spring.datasource.url", () -> H2_MEM_URL);
        registry.add("spring.flyway.placeholders.jsonFormat", () -> "FORMAT JSON");
    }

    @Value("${local.server.port}")
    int port;

    @Autowired
    RequestLogRepository requestLogRepository;

    private final RestClient client = RestClient.create();

    private String imexBase() {
        return "http://localhost:" + port + "/api/import-export";
    }

    private String endpointsBase() {
        return "http://localhost:" + port + "/api/endpoints";
    }

    private String settingsBase() {
        return "http://localhost:" + port + "/api/settings";
    }

    private String mockBase() {
        return "http://localhost:" + mockPort;
    }

    @Test
    void exportIncludesSchemaVersion() {
        String branchId = UUID.randomUUID().toString();
        SeededEndpoint seeded = seedEndpoint("GET", uniquePath("imex-export-schema"), branchId, "{\"ok\":true}");
        client.put()
                .uri(settingsBase())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new UpdateGlobalSettingsRequest(404, "{\"error\":\"not found\"}", "application/json"))
                .retrieve()
                .toBodilessEntity();

        ResponseEntity<Map<String, Object>> response =
                client.post()
                        .uri(imexBase() + "/export")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("includeSettings", true))
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("schemaVersion")).isEqualTo(1);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> endpoints = (List<Map<String, Object>>) body.get("endpoints");
        assertThat(endpoints).isNotEmpty();
        assertThat(endpoints)
                .anySatisfy(ep -> {
                    assertThat(ep.get("id")).isEqualTo(seeded.id().toString());
                    assertThat(ep.get("method")).isEqualTo("GET");
                    assertThat(ep.get("path")).isEqualTo(seeded.path());
                    @SuppressWarnings("unchecked")
                    Map<String, Object> config = (Map<String, Object>) ep.get("config");
                    assertThat(config).isNotNull();
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> responses = (List<Map<String, Object>>) config.get("responses");
                    assertThat(responses).isNotEmpty();
                    assertThat(responses.getFirst().get("id")).isEqualTo(branchId);
                    assertThat(responses.getFirst().get("body")).isEqualTo("{\"ok\":true}");
                });

        @SuppressWarnings("unchecked")
        Map<String, Object> settings = (Map<String, Object>) body.get("settings");
        assertThat(settings).isNotNull();
        assertThat(settings.get("fallbackStatus")).isEqualTo(404);
        assertThat(settings.get("fallbackBody")).isEqualTo("{\"error\":\"not found\"}");
        assertThat(settings.get("fallbackContentType")).isEqualTo("application/json");
    }

    @Test
    void exportSelectedIds() {
        SeededEndpoint keep = seedEndpoint("GET", uniquePath("imex-export-keep"), UUID.randomUUID().toString(), "keep");
        SeededEndpoint drop = seedEndpoint("GET", uniquePath("imex-export-drop"), UUID.randomUUID().toString(), "drop");

        Map<String, Object> request = new HashMap<>();
        request.put("endpointIds", List.of(keep.id().toString()));
        request.put("includeSettings", false);

        ResponseEntity<Map<String, Object>> response =
                client.post()
                        .uri(imexBase() + "/export")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("schemaVersion")).isEqualTo(1);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> endpoints = (List<Map<String, Object>>) body.get("endpoints");
        assertThat(endpoints).hasSize(1);
        assertThat(endpoints.getFirst().get("id")).isEqualTo(keep.id().toString());
        assertThat(endpoints.getFirst().get("path")).isEqualTo(keep.path());
        assertThat(endpoints)
                .noneSatisfy(ep -> assertThat(ep.get("id")).isEqualTo(drop.id().toString()));
    }

    @Test
    void exportAnonymize() {
        String branchId = UUID.randomUUID().toString();
        String path = uniquePath("imex-export-anon");
        SeededEndpoint seeded = seedEndpoint("POST", path, branchId, "{\"anon\":true}");

        ResponseEntity<Map<String, Object>> response =
                client.post()
                        .uri(imexBase() + "/export")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("anonymize", true, "includeSettings", false))
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("schemaVersion")).isEqualTo(1);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> endpoints = (List<Map<String, Object>>) body.get("endpoints");
        assertThat(endpoints)
                .anySatisfy(ep -> {
                    assertThat(ep.get("path")).isEqualTo(path);
                    assertThat(ep.get("method")).isEqualTo("POST");
                    assertThat(ep.get("id")).isNotEqualTo(seeded.id().toString());
                    @SuppressWarnings("unchecked")
                    Map<String, Object> config = (Map<String, Object>) ep.get("config");
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> responses = (List<Map<String, Object>>) config.get("responses");
                    assertThat(responses).isNotEmpty();
                    assertThat(responses.getFirst().get("id")).isNotEqualTo(branchId);
                });
    }

    @Test
    void exportOmitSettings() {
        seedEndpoint("GET", uniquePath("imex-export-omit-settings"), UUID.randomUUID().toString(), "x");

        ResponseEntity<Map<String, Object>> response =
                client.post()
                        .uri(imexBase() + "/export")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("includeSettings", false))
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("schemaVersion")).isEqualTo(1);
        assertThat(body.get("settings")).isNull();
    }

    @Test
    void previewConflicts() throws IOException {
        SeededEndpoint seeded =
                seedEndpoint(
                        "GET",
                        uniquePath("imex-conflict-id-local"),
                        UUID.randomUUID().toString(),
                        "{\"local\":true}");
        int countBefore = endpointCount();

        String conflictId =
                loadFixture("imex/conflict-id.json")
                        .replace(CONFLICT_ID_SEED.toString(), seeded.id().toString());
        ResponseEntity<Map<String, Object>> response =
                client.post()
                        .uri(imexBase() + "/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"document\":" + conflictId + ",\"strategy\":\"MERGE\"}")
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> conflicts = (List<Map<String, Object>>) body.get("conflicts");
        assertThat(conflicts).isNotEmpty();
        assertThat(conflicts)
                .anySatisfy(
                        row -> {
                            assertThat(row.get("type")).isEqualTo("ID");
                            assertThat(row.get("defaultAction")).isEqualTo("OVERWRITE");
                            assertThat(row.get("incomingId")).isEqualTo(seeded.id().toString());
                            assertThat(row.get("localId")).isEqualTo(seeded.id().toString());
                        });

        assertThat(endpointCount()).isEqualTo(countBefore);
    }

    @Test
    void previewPathMethodConflict() throws IOException {
        seedEndpoint("GET", "/imex/seed-conflict", UUID.randomUUID().toString(), "{\"local\":true}");
        int countBefore = endpointCount();

        String fixture = loadFixture("imex/conflict-path-method.json");
        ResponseEntity<Map<String, Object>> response =
                client.post()
                        .uri(imexBase() + "/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"document\":" + fixture + ",\"strategy\":\"MERGE\"}")
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> conflicts = (List<Map<String, Object>>) body.get("conflicts");
        assertThat(conflicts)
                .anySatisfy(row -> assertThat(row.get("type")).isEqualTo("PATH_METHOD"));
        assertThat(endpointCount()).isEqualTo(countBefore);
    }

    @Test
    void previewReplaceReportsLocalCount() throws IOException {
        seedEndpoint("GET", uniquePath("imex-preview-replace"), UUID.randomUUID().toString(), "x");
        int localCount = endpointCount();

        String packageJson = loadFixture("imex/valid-minimal.json");
        ResponseEntity<Map<String, Object>> response =
                client.post()
                        .uri(imexBase() + "/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"document\":" + packageJson + ",\"strategy\":\"REPLACE\"}")
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("localEndpointCount")).isEqualTo(localCount);
        assertThat(endpointCount()).isEqualTo(localCount);
    }

    @Test
    void mergeAndReplace() {
        // OVERWRITE (default): same id, new body
        String overwritePath = uniquePath("imex-merge-ow");
        SeededEndpoint overwriteLocal =
                seedEndpoint("GET", overwritePath, UUID.randomUUID().toString(), "{\"local\":\"ow\"}");
        Map<String, Object> overwriteDoc =
                packageWithEndpoint(
                        overwriteLocal.id(),
                        "GET",
                        overwritePath,
                        "{\"imported\":\"overwrite\"}");

        ResponseEntity<Map<String, Object>> overwriteResult =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(
                                Map.of(
                                        "document",
                                        overwriteDoc,
                                        "strategy",
                                        "MERGE",
                                        "importSettings",
                                        false,
                                        "resolutions",
                                        List.of()))
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(overwriteResult.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> owBody = overwriteResult.getBody();
        assertThat(owBody).isNotNull();
        assertThat(owBody.get("overwritten")).isEqualTo(1);
        assertThat(owBody.get("created")).isEqualTo(0);
        assertThat(owBody.get("skipped")).isEqualTo(0);
        assertThat(owBody.get("createdFromConflict")).isEqualTo(0);
        assertThat(owBody.get("settingsImported")).isEqualTo(false);

        ResponseEntity<MockEndpointResponse> afterOw =
                client.get()
                        .uri(endpointsBase() + "/" + overwriteLocal.id())
                        .retrieve()
                        .toEntity(MockEndpointResponse.class);
        assertThat(afterOw.getBody()).isNotNull();
        assertThat(afterOw.getBody().config().responses().getFirst().body())
                .isEqualTo("{\"imported\":\"overwrite\"}");

        // SKIP: conflict key = local id → body unchanged
        String skipPath = uniquePath("imex-merge-skip");
        SeededEndpoint skipLocal =
                seedEndpoint("GET", skipPath, UUID.randomUUID().toString(), "{\"local\":\"skip\"}");
        Map<String, Object> skipDoc =
                packageWithEndpoint(skipLocal.id(), "GET", skipPath, "{\"imported\":\"skip\"}");

        ResponseEntity<Map<String, Object>> skipResult =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(
                                Map.of(
                                        "document",
                                        skipDoc,
                                        "strategy",
                                        "MERGE",
                                        "importSettings",
                                        false,
                                        "resolutions",
                                        List.of(
                                                Map.of(
                                                        "conflictKey",
                                                        skipLocal.id().toString(),
                                                        "action",
                                                        "SKIP"))))
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(skipResult.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(skipResult.getBody()).isNotNull();
        assertThat(skipResult.getBody().get("skipped")).isEqualTo(1);
        assertThat(skipResult.getBody().get("overwritten")).isEqualTo(0);

        ResponseEntity<MockEndpointResponse> afterSkip =
                client.get()
                        .uri(endpointsBase() + "/" + skipLocal.id())
                        .retrieve()
                        .toEntity(MockEndpointResponse.class);
        assertThat(afterSkip.getBody()).isNotNull();
        assertThat(afterSkip.getBody().config().responses().getFirst().body())
                .isEqualTo("{\"local\":\"skip\"}");

        // CREATE: path conflict → new UUID even when path collides
        String createPath = uniquePath("imex-merge-create");
        SeededEndpoint createLocal =
                seedEndpoint("GET", createPath, UUID.randomUUID().toString(), "{\"local\":\"create\"}");
        UUID incomingId = UUID.randomUUID();
        Map<String, Object> createDoc =
                packageWithEndpoint(incomingId, "GET", createPath, "{\"imported\":\"create\"}");

        ResponseEntity<Map<String, Object>> createResult =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(
                                Map.of(
                                        "document",
                                        createDoc,
                                        "strategy",
                                        "MERGE",
                                        "importSettings",
                                        false,
                                        "resolutions",
                                        List.of(
                                                Map.of(
                                                        "conflictKey",
                                                        createLocal.id().toString(),
                                                        "action",
                                                        "CREATE"))))
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(createResult.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(createResult.getBody()).isNotNull();
        assertThat(createResult.getBody().get("createdFromConflict")).isEqualTo(1);

        ResponseEntity<MockEndpointResponse[]> listed =
                client.get().uri(endpointsBase()).retrieve().toEntity(MockEndpointResponse[].class);
        assertThat(listed.getBody()).isNotNull();
        assertThat(listed.getBody())
                .filteredOn(ep -> createPath.equals(ep.path()))
                .hasSizeGreaterThanOrEqualTo(2)
                .anySatisfy(ep -> assertThat(ep.id()).isNotEqualTo(createLocal.id()));
    }

    @Test
    void replaceDeletesOnlyEndpoints() {
        SeededEndpoint seeded =
                seedEndpoint(
                        "GET",
                        uniquePath("imex-replace-logs"),
                        UUID.randomUUID().toString(),
                        "{\"keep-log\":true}");
        RequestLog log = new RequestLog();
        log.setTimestamp(Instant.now());
        log.setMethod("GET");
        log.setNormalizedPath(seeded.path());
        log.setStatusCode(200);
        log.setOutcome(LogOutcome.MATCHED);
        log.setDurationMs(1L);
        log.setEndpointId(seeded.id());
        log.setRequestBodyTruncated(false);
        log.setResponseBodySizeBytes(0);
        log.setDelaySaturated(false);
        log.setDynamicRenderFailed(false);
        RequestLog savedLog = requestLogRepository.save(log);
        long logsBefore = requestLogRepository.count();

        String newPath = uniquePath("imex-replace-only");
        UUID newId = UUID.randomUUID();
        Map<String, Object> doc = packageWithEndpoint(newId, "GET", newPath, "{\"replaced\":true}");

        ResponseEntity<Map<String, Object>> result =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(
                                Map.of(
                                        "document",
                                        doc,
                                        "strategy",
                                        "REPLACE",
                                        "importSettings",
                                        false,
                                        "resolutions",
                                        List.of()))
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(requestLogRepository.count()).isEqualTo(logsBefore);
        assertThat(requestLogRepository.findById(savedLog.getId())).isPresent();

        ResponseEntity<MockEndpointResponse[]> listed =
                client.get().uri(endpointsBase()).retrieve().toEntity(MockEndpointResponse[].class);
        assertThat(listed.getBody()).isNotNull();
        assertThat(listed.getBody())
                .anySatisfy(
                        ep -> {
                            assertThat(ep.id()).isEqualTo(newId);
                            assertThat(ep.path()).isEqualTo(newPath);
                        });
        assertThat(listed.getBody())
                .noneSatisfy(ep -> assertThat(ep.id()).isEqualTo(seeded.id()));
    }

    @Test
    void replaceRollback() {
        String keeperPath = uniquePath("imex-replace-keeper");
        SeededEndpoint keeper =
                seedEndpoint("GET", keeperPath, UUID.randomUUID().toString(), "{\"keeper\":true}");
        int countBefore = endpointCount();

        String validPath = uniquePath("imex-replace-valid");
        String invalidPath = uniquePath("imex-replace-invalid");
        String documentJson =
                """
                {
                  "schemaVersion": 1,
                  "exportedAt": "2026-07-23T09:00:00Z",
                  "endpoints": [
                    {
                      "id": "%s",
                      "method": "GET",
                      "path": "%s",
                      "priority": 5,
                      "enabled": true,
                      "config": {
                        "description": "valid first",
                        "responses": [
                          {
                            "id": "branch-ok",
                            "name": "OK",
                            "enabled": true,
                            "isDefault": true,
                            "statusCode": 200,
                            "contentType": "application/json",
                            "bodyMode": "static",
                            "body": "{\\"ok\\":true}"
                          }
                        ]
                      }
                    },
                    {
                      "id": "%s",
                      "method": "GET",
                      "path": "%s",
                      "priority": 5,
                      "enabled": true,
                      "config": {
                        "description": "invalid — no default branch",
                        "responses": [
                          {
                            "id": "branch-bad",
                            "name": "Bad",
                            "enabled": true,
                            "isDefault": false,
                            "statusCode": 200,
                            "contentType": "application/json",
                            "bodyMode": "static",
                            "body": "{\\"bad\\":true}"
                          }
                        ]
                      }
                    }
                  ]
                }
                """
                        .formatted(
                                UUID.randomUUID(),
                                validPath,
                                UUID.randomUUID(),
                                invalidPath);

        ResponseEntity<Map<String, Object>> response =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PROBLEM_JSON)
                        .body(
                                "{\"document\":"
                                        + documentJson
                                        + ",\"strategy\":\"REPLACE\",\"importSettings\":false,\"resolutions\":[]}")
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .body(res.bodyTo(JSON_MAP)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Map<String, Object> problem = response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.get("code")).isEqualTo("IMEX_VALIDATION");

        assertThat(endpointCount()).isEqualTo(countBefore);
        ResponseEntity<MockEndpointResponse> keeperAfter =
                client.get()
                        .uri(endpointsBase() + "/" + keeper.id())
                        .retrieve()
                        .toEntity(MockEndpointResponse.class);
        assertThat(keeperAfter.getBody()).isNotNull();
        assertThat(keeperAfter.getBody().config().responses().getFirst().body())
                .isEqualTo("{\"keeper\":true}");
    }

    @Test
    void rejectSchemaVersion() throws IOException {
        String unsupported = loadFixture("imex/unsupported-schema.json");
        ResponseEntity<Map<String, Object>> response =
                client.post()
                        .uri(imexBase() + "/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PROBLEM_JSON)
                        .body("{\"document\":" + unsupported + ",\"strategy\":\"MERGE\"}")
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .body(res.bodyTo(JSON_MAP)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Map<String, Object> problem = response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.get("code")).isEqualTo("IMEX_VALIDATION");
    }

    /**
     * COMPAT-01 / D-05: unrecognized bodyRule.type fails loud (HTTP 400 ProblemDetail).
     * Jackson HttpMessageNotReadable — do not require code=IMEX_VALIDATION (Pitfall 3).
     */
    @Test
    void rejectUnknownBodyMatchType() {
        Map<String, Object> bodyRule = new HashMap<>();
        bodyRule.put("type", "NOT_A_REAL_TYPE");

        Map<String, Object> branch = new HashMap<>();
        branch.put("id", "branch-" + UUID.randomUUID());
        branch.put("name", "OK");
        branch.put("enabled", true);
        branch.put("isDefault", true);
        branch.put("statusCode", 200);
        branch.put("contentType", "application/json");
        branch.put("bodyMode", "static");
        branch.put("body", "{\"x\":1}");
        branch.put("bodyRule", bodyRule);

        Map<String, Object> config = new HashMap<>();
        config.put("description", "unknown body type");
        config.put("responses", List.of(branch));

        Map<String, Object> endpoint = new HashMap<>();
        endpoint.put("id", UUID.randomUUID().toString());
        endpoint.put("method", "GET");
        endpoint.put("path", uniquePath("imex-unknown-body-type"));
        endpoint.put("priority", 5);
        endpoint.put("enabled", true);
        endpoint.put("config", config);

        Map<String, Object> document = new HashMap<>();
        document.put("schemaVersion", 1);
        document.put("exportedAt", "2026-07-23T09:00:00Z");
        document.put("endpoints", List.of(endpoint));

        ResponseEntity<Map<String, Object>> response =
                client.post()
                        .uri(imexBase() + "/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PROBLEM_JSON)
                        .body(Map.of("document", document, "strategy", "MERGE"))
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .body(res.bodyTo(JSON_MAP)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Map<String, Object> problem = response.getBody();
        assertThat(problem).isNotNull();
        // Do not assert code=IMEX_VALIDATION — Jackson enum failure may omit it
    }

    /**
     * D-16 / D-18 item 4: unknown multipartFields[].op fails loud on preview (never silent drop).
     */
    @Test
    void rejectUnknownMultipartFieldOp() {
        Map<String, Object> field = new HashMap<>();
        field.put("name", "token");
        field.put("op", "NOT_A_REAL_OP");
        field.put("value", "abc");

        Map<String, Object> bodyRule = new HashMap<>();
        bodyRule.put("type", "MULTIPART_FIELDS");
        bodyRule.put("multipartFields", List.of(field));

        Map<String, Object> branch = new HashMap<>();
        branch.put("id", "branch-" + UUID.randomUUID());
        branch.put("name", "OK");
        branch.put("enabled", true);
        branch.put("isDefault", true);
        branch.put("statusCode", 200);
        branch.put("contentType", "application/json");
        branch.put("bodyMode", "static");
        branch.put("body", "{\"x\":1}");
        branch.put("bodyRule", bodyRule);

        Map<String, Object> config = new HashMap<>();
        config.put("description", "unknown multipart op");
        config.put("responses", List.of(branch));

        Map<String, Object> endpoint = new HashMap<>();
        endpoint.put("id", UUID.randomUUID().toString());
        endpoint.put("method", "POST");
        endpoint.put("path", uniquePath("imex-unknown-multipart-op"));
        endpoint.put("priority", 5);
        endpoint.put("enabled", true);
        endpoint.put("config", config);

        Map<String, Object> document = new HashMap<>();
        document.put("schemaVersion", 1);
        document.put("exportedAt", "2026-07-23T09:00:00Z");
        document.put("endpoints", List.of(endpoint));

        ResponseEntity<Map<String, Object>> response =
                client.post()
                        .uri(imexBase() + "/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PROBLEM_JSON)
                        .body(Map.of("document", document, "strategy", "MERGE"))
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .body(res.bodyTo(JSON_MAP)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Map<String, Object> problem = response.getBody();
        assertThat(problem).isNotNull();
        // Do not assert code=IMEX_VALIDATION — Jackson enum failure may omit it
    }

    /**
     * D-16 / MPART-05: schemaVersion 1 additive IMEX round-trips MULTIPART_FIELDS + multipartFields.
     */
    @Test
    void multipartFieldsRoundTripSchemaVersion1() {
        String path = uniquePath("imex-multipart-fields");
        String branchId = UUID.randomUUID().toString();
        MockConfig.BodyRule bodyRule =
                new MockConfig.BodyRule(
                        BodyMatchType.MULTIPART_FIELDS,
                        null,
                        null,
                        null,
                        null,
                        List.of(
                                new MockConfig.MultipartFieldRule(
                                        "file", MultipartFieldOp.PRESENT, null),
                                new MockConfig.MultipartFieldRule(
                                        "token", MultipartFieldOp.EQUALS, "abc")));
        MockConfig.ResponseBranch branch =
                new MockConfig.ResponseBranch(
                        branchId,
                        "OK",
                        true,
                        null,
                        true,
                        null,
                        null,
                        bodyRule,
                        200,
                        "application/json",
                        null,
                        MockConfig.BodyMode.STATIC,
                        "{\"mp\":true}",
                        null,
                        null,
                        null,
                        null);
        MockConfig config =
                new MockConfig("multipart imex seed", List.of(branch), null, null, null, null, null);
        CreateMockEndpointRequest createRequest =
                new CreateMockEndpointRequest("POST", path, config, 5, true);
        ResponseEntity<MockEndpointCreateResponse> created =
                client.post()
                        .uri(endpointsBase())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(createRequest)
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).isNotNull();
        UUID endpointId = created.getBody().endpoint().id();

        ResponseEntity<Map<String, Object>> exported =
                client.post()
                        .uri(imexBase() + "/export")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(
                                Map.of(
                                        "endpointIds",
                                        List.of(endpointId.toString()),
                                        "includeSettings",
                                        false))
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(exported.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> exportBody = exported.getBody();
        assertThat(exportBody).isNotNull();
        assertThat(exportBody.get("schemaVersion")).isEqualTo(1);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> endpoints = (List<Map<String, Object>>) exportBody.get("endpoints");
        assertThat(endpoints).hasSize(1);
        @SuppressWarnings("unchecked")
        Map<String, Object> epConfig = (Map<String, Object>) endpoints.getFirst().get("config");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> responses = (List<Map<String, Object>>) epConfig.get("responses");
        @SuppressWarnings("unchecked")
        Map<String, Object> exportedBodyRule =
                (Map<String, Object>) responses.getFirst().get("bodyRule");
        assertThat(exportedBodyRule.get("type")).isEqualTo("MULTIPART_FIELDS");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> exportedFields =
                (List<Map<String, Object>>) exportedBodyRule.get("multipartFields");
        assertThat(exportedFields).hasSize(2);
        assertThat(exportedFields.get(0).get("name")).isEqualTo("file");
        assertThat(exportedFields.get(0).get("op")).isEqualTo("PRESENT");
        assertThat(exportedFields.get(1).get("name")).isEqualTo("token");
        assertThat(exportedFields.get(1).get("op")).isEqualTo("EQUALS");
        assertThat(exportedFields.get(1).get("value")).isEqualTo("abc");

        ResponseEntity<Map<String, Object>> imported =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(
                                Map.of(
                                        "document",
                                        exportBody,
                                        "strategy",
                                        "REPLACE",
                                        "importSettings",
                                        false,
                                        "resolutions",
                                        List.of()))
                        .retrieve()
                        .toEntity(JSON_MAP);
        assertThat(imported.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<MockEndpointResponse> got =
                client.get()
                        .uri(endpointsBase() + "/" + endpointId)
                        .retrieve()
                        .toEntity(MockEndpointResponse.class);
        assertThat(got.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(got.getBody()).isNotNull();
        MockConfig.BodyRule restored =
                got.getBody().config().responses().getFirst().bodyRule();
        assertThat(restored).isNotNull();
        assertThat(restored.type()).isEqualTo(BodyMatchType.MULTIPART_FIELDS);
        assertThat(restored.multipartFields()).hasSize(2);
        assertThat(restored.multipartFields().get(0).name()).isEqualTo("file");
        assertThat(restored.multipartFields().get(0).op()).isEqualTo(MultipartFieldOp.PRESENT);
        assertThat(restored.multipartFields().get(1).name()).isEqualTo("token");
        assertThat(restored.multipartFields().get(1).op()).isEqualTo(MultipartFieldOp.EQUALS);
        assertThat(restored.multipartFields().get(1).value()).isEqualTo("abc");
    }

    @Test
    void preserveIdRoundTrip() {
        String path = uniquePath("imex-preserve-id");
        String liveBody = "{\"preserve\":true}";
        SeededEndpoint seeded = seedEndpoint("GET", path, UUID.randomUUID().toString(), liveBody);

        ResponseEntity<Map<String, Object>> exported =
                client.post()
                        .uri(imexBase() + "/export")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(
                                Map.of(
                                        "endpointIds",
                                        List.of(seeded.id().toString()),
                                        "includeSettings",
                                        false))
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(exported.getBody()).isNotNull();
        seedEndpoint(
                "GET",
                uniquePath("imex-preserve-wipe-extra"),
                UUID.randomUUID().toString(),
                "extra");

        ResponseEntity<Map<String, Object>> imported =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(
                                Map.of(
                                        "document",
                                        exported.getBody(),
                                        "strategy",
                                        "REPLACE",
                                        "importSettings",
                                        false,
                                        "resolutions",
                                        List.of()))
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(imported.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<MockEndpointResponse> got =
                client.get()
                        .uri(endpointsBase() + "/" + seeded.id())
                        .retrieve()
                        .toEntity(MockEndpointResponse.class);
        assertThat(got.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(got.getBody()).isNotNull();
        assertThat(got.getBody().id()).isEqualTo(seeded.id());
        assertThat(got.getBody().path()).isEqualTo(path);

        ResponseEntity<String> mockHit =
                client.get().uri(mockBase() + path).retrieve().toEntity(String.class);
        assertThat(mockHit.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mockHit.getBody()).isEqualTo(liveBody);
    }

    @Test
    void importSettingsFalse() {
        client.put()
                .uri(settingsBase())
                .contentType(MediaType.APPLICATION_JSON)
                .body(
                        new UpdateGlobalSettingsRequest(
                                418, "{\"local\":\"teapot\"}", "application/json"))
                .retrieve()
                .toBodilessEntity();

        String path = uniquePath("imex-settings-gate");
        Map<String, Object> doc = packageWithEndpoint(UUID.randomUUID(), "GET", path, "{\"x\":1}");
        doc.put(
                "settings",
                Map.of(
                        "fallbackStatus",
                        503,
                        "fallbackBody",
                        "{\"imported\":true}",
                        "fallbackContentType",
                        "application/json"));

        ResponseEntity<Map<String, Object>> result =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(
                                Map.of(
                                        "document",
                                        doc,
                                        "strategy",
                                        "MERGE",
                                        "importSettings",
                                        false,
                                        "resolutions",
                                        List.of()))
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody()).isNotNull();
        assertThat(result.getBody().get("settingsImported")).isEqualTo(false);

        ResponseEntity<Map<String, Object>> settings =
                client.get().uri(settingsBase()).retrieve().toEntity(JSON_MAP);
        assertThat(settings.getBody()).isNotNull();
        assertThat(settings.getBody().get("fallbackStatus")).isEqualTo(418);
        assertThat(settings.getBody().get("fallbackBody")).isEqualTo("{\"local\":\"teapot\"}");
    }

    @Test
    void mergeDuplicateMethodPathSameBatch() {
        // IMEX WR-01 / D-02: two same method+path rows in one package → REPLACE wipe+insert
        // must not fail when second row OVERWRITEs sticky-new first sibling.
        String sharedPath = uniquePath("imex-dup-path");
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();
        Map<String, Object> document =
                packageWithEndpoints(
                        List.of(
                                endpointEntry(id1, "GET", sharedPath, "{\"a\":1}"),
                                endpointEntry(id2, "GET", sharedPath, "{\"b\":2}")));

        ResponseEntity<Map<String, Object>> result =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(
                                Map.of(
                                        "document",
                                        document,
                                        "strategy",
                                        "REPLACE",
                                        "importSettings",
                                        false,
                                        "resolutions",
                                        List.of()))
                        .retrieve()
                        .toEntity(JSON_MAP);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = result.getBody();
        assertThat(body).isNotNull();
        int created = ((Number) body.get("created")).intValue();
        int overwritten = ((Number) body.get("overwritten")).intValue();
        assertThat(created + overwritten).isGreaterThanOrEqualTo(1);
        assertThat(endpointCount()).isGreaterThanOrEqualTo(1);
    }

    private static Map<String, Object> packageWithEndpoints(List<Map<String, Object>> endpoints) {
        Map<String, Object> document = new HashMap<>();
        document.put("schemaVersion", 1);
        document.put("exportedAt", "2026-07-23T09:00:00Z");
        document.put("endpoints", endpoints);
        return document;
    }

    private static Map<String, Object> endpointEntry(
            UUID id, String method, String path, String body) {
        Map<String, Object> branch = new HashMap<>();
        branch.put("id", "branch-" + UUID.randomUUID());
        branch.put("name", "OK");
        branch.put("enabled", true);
        branch.put("isDefault", true);
        branch.put("statusCode", 200);
        branch.put("contentType", "application/json");
        branch.put("bodyMode", "static");
        branch.put("body", body);

        Map<String, Object> config = new HashMap<>();
        config.put("description", "imex test");
        config.put("responses", List.of(branch));

        Map<String, Object> endpoint = new HashMap<>();
        endpoint.put("id", id.toString());
        endpoint.put("method", method);
        endpoint.put("path", path);
        endpoint.put("priority", 5);
        endpoint.put("enabled", true);
        endpoint.put("config", config);
        return endpoint;
    }

    private static Map<String, Object> packageWithEndpoint(
            UUID id, String method, String path, String body) {
        Map<String, Object> branch = new HashMap<>();
        branch.put("id", "branch-" + UUID.randomUUID());
        branch.put("name", "OK");
        branch.put("enabled", true);
        branch.put("isDefault", true);
        branch.put("statusCode", 200);
        branch.put("contentType", "application/json");
        branch.put("bodyMode", "static");
        branch.put("body", body);

        Map<String, Object> config = new HashMap<>();
        config.put("description", "imex test");
        config.put("responses", List.of(branch));

        Map<String, Object> endpoint = new HashMap<>();
        endpoint.put("id", id.toString());
        endpoint.put("method", method);
        endpoint.put("path", path);
        endpoint.put("priority", 5);
        endpoint.put("enabled", true);
        endpoint.put("config", config);

        Map<String, Object> document = new HashMap<>();
        document.put("schemaVersion", 1);
        document.put("exportedAt", "2026-07-23T09:00:00Z");
        document.put("endpoints", List.of(endpoint));
        return document;
    }

    private SeededEndpoint seedEndpoint(String method, String path, String branchId, String body) {
        MockConfig config = seedConfig("imex export seed", branchId, body);
        CreateMockEndpointRequest request = new CreateMockEndpointRequest(method, path, config, 5, true);
        ResponseEntity<MockEndpointCreateResponse> created =
                client.post()
                        .uri(endpointsBase())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).isNotNull();
        UUID id = created.getBody().endpoint().id();
        return new SeededEndpoint(id, path);
    }

    private int endpointCount() {
        ResponseEntity<MockEndpointResponse[]> response =
                client.get().uri(endpointsBase()).retrieve().toEntity(MockEndpointResponse[].class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        return response.getBody().length;
    }

    private static MockConfig seedConfig(String description, String branchId, String body) {
        MockConfig.ResponseBranch branch =
                new MockConfig.ResponseBranch(
                        branchId,
                        "OK",
                        true,
                        null,
                        true,
                        null,
                        null,
                        null,
                        200,
                        "application/json",
                        null,
                        MockConfig.BodyMode.STATIC,
                        body,
                        null,
                        null,
                        null,
                        null);
        return new MockConfig(description, List.of(branch), null, null, null, null, null);
    }

    private static String uniquePath(String prefix) {
        return "/" + prefix + "-" + UUID.randomUUID();
    }

    private static String loadFixture(String classpath) throws IOException {
        ClassPathResource resource = new ClassPathResource(classpath);
        return resource.getContentAsString(StandardCharsets.UTF_8);
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }

    private record SeededEndpoint(UUID id, String path) {
    }
}

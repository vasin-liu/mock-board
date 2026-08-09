package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.MockEndpointResponse;
import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.JsonAssertOp;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Failsafe IT for SC-6 / D-17: create → export → wipe (REPLACE empty) → import → mock-plane hit.
 * Never deletes {@code request_log} during wipe (REPLACE endpoints only).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ImportExportRoundTripIT {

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
    int serverPort;

    private final RestClient client = RestClient.create();

    private RestClient adminClient() {
        return RestClient.create("http://localhost:" + serverPort);
    }

    private RestClient mockClient() {
        return RestClient.create("http://localhost:" + mockPort);
    }

    private String imexBase() {
        return "http://localhost:" + serverPort + "/api/import-export";
    }

    private String endpointsBase() {
        return "http://localhost:" + serverPort + "/api/endpoints";
    }

    @Test
    void exportWipeImportMockHit() {
        String path = "/imex-rt-" + UUID.randomUUID();
        String liveBody = "{\"roundTrip\":true}";
        String branchId = UUID.randomUUID().toString();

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
                        liveBody,
                        null,
                        null,
                        null,
                        null);
        MockConfig config = new MockConfig("round-trip", List.of(branch), null, null, null, null, null);
        CreateMockEndpointRequest createReq =
                new CreateMockEndpointRequest("GET", path, config, 5, true);

        ResponseEntity<MockEndpointCreateResponse> created =
                adminClient()
                        .post()
                        .uri(endpointsBase())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(createReq)
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).isNotNull();
        UUID endpointId = created.getBody().endpoint().id();

        // Prove LIVE before export
        Hit before = mockHit(path);
        assertThat(before.status().value()).isEqualTo(200);
        assertThat(before.body()).isEqualTo(liveBody);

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
        assertThat(exported.getBody()).isNotNull();
        assertThat(exported.getBody().get("schemaVersion")).isEqualTo(1);

        // Wipe: REPLACE with empty endpoints package (does not touch request_log)
        Map<String, Object> emptyPackage = new HashMap<>();
        emptyPackage.put("schemaVersion", 1);
        emptyPackage.put("exportedAt", "2026-07-23T12:00:00Z");
        emptyPackage.put("endpoints", List.of());

        ResponseEntity<Map<String, Object>> wiped =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(
                                Map.of(
                                        "document",
                                        emptyPackage,
                                        "strategy",
                                        "REPLACE",
                                        "importSettings",
                                        false,
                                        "resolutions",
                                        List.of()))
                        .retrieve()
                        .toEntity(JSON_MAP);
        assertThat(wiped.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<MockEndpointResponse[]> afterWipe =
                adminClient().get().uri(endpointsBase()).retrieve().toEntity(MockEndpointResponse[].class);
        assertThat(afterWipe.getBody()).isNotNull();
        assertThat(afterWipe.getBody()).isEmpty();

        Hit wipedHit = mockHit(path);
        assertThat(wipedHit.status().value()).isNotEqualTo(200);

        // Re-import exported package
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

        Hit after = mockHit(path);
        assertThat(after.status().value()).isEqualTo(200);
        assertThat(after.contentType()).isNotNull();
        assertThat(after.contentType()).startsWith("application/json");
        assertThat(after.body()).isEqualTo(liveBody);
    }

    /**
     * COMPAT-01 / D-01 / D-02 / D-06: JSON_ASSERT + legacy JSON_PATH sibling survive
     * export → REPLACE wipe → import with schemaVersion 1 and LIVE dispatch.
     */
    @Test
    void jsonAssertAndLegacyJsonPathRoundTrip() {
        String assertPath = "/imex-ja-" + UUID.randomUUID();
        String legacyPath = "/imex-jp-" + UUID.randomUUID();
        String matchBody = "imex-matched-exists-eq";

        MockConfig.BodyRule assertRule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        null,
                        null,
                        List.of(
                                new MockConfig.BodyAssert("$.user", JsonAssertOp.EXISTS, null),
                                new MockConfig.BodyAssert("$.id", JsonAssertOp.EQ, "\"u1\"")), null, null);
        MockConfig.ResponseBranch matchBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        "match",
                        true,
                        null,
                        false,
                        null,
                        null,
                        assertRule,
                        200,
                        "text/plain",
                        null,
                        MockConfig.BodyMode.STATIC,
                        matchBody,
                        null,
                        null,
                        null,
                        null);
        MockConfig.ResponseBranch defaultBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        "default",
                        true,
                        null,
                        true,
                        null,
                        null,
                        null,
                        200,
                        "text/plain",
                        null,
                        MockConfig.BodyMode.STATIC,
                        "default",
                        null,
                        null,
                        null,
                        null);
        MockConfig assertConfig =
                new MockConfig("imex-json-assert", List.of(matchBranch, defaultBranch), null, null, null, null, null);

        ResponseEntity<MockEndpointCreateResponse> createdA =
                adminClient()
                        .post()
                        .uri(endpointsBase())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(new CreateMockEndpointRequest("POST", assertPath, assertConfig, 5, true))
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);
        assertThat(createdA.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(createdA.getBody()).isNotNull();
        UUID endpointA = createdA.getBody().endpoint().id();

        MockConfig.BodyRule legacyRule =
                new MockConfig.BodyRule(BodyMatchType.JSON_PATH, "$.legacy", null, null, null, null);
        MockConfig.ResponseBranch legacyBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        "legacy",
                        true,
                        null,
                        true,
                        null,
                        null,
                        legacyRule,
                        200,
                        "text/plain",
                        null,
                        MockConfig.BodyMode.STATIC,
                        "legacy-ok",
                        null,
                        null,
                        null,
                        null);
        MockConfig legacyConfig =
                new MockConfig("imex-json-path", List.of(legacyBranch), null, null, null, null, null);

        ResponseEntity<MockEndpointCreateResponse> createdB =
                adminClient()
                        .post()
                        .uri(endpointsBase())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(new CreateMockEndpointRequest("GET", legacyPath, legacyConfig, 5, true))
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);
        assertThat(createdB.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(createdB.getBody()).isNotNull();
        UUID endpointB = createdB.getBody().endpoint().id();

        ResponseEntity<Map<String, Object>> exported =
                client.post()
                        .uri(imexBase() + "/export")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(
                                Map.of(
                                        "endpointIds",
                                        List.of(endpointA.toString(), endpointB.toString()),
                                        "includeSettings",
                                        false))
                        .retrieve()
                        .toEntity(JSON_MAP);
        assertThat(exported.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(exported.getBody()).isNotNull();
        assertThat(exported.getBody().get("schemaVersion")).isEqualTo(1);

        Map<String, Object> emptyPackage = new HashMap<>();
        emptyPackage.put("schemaVersion", 1);
        emptyPackage.put("exportedAt", "2026-07-23T12:00:00Z");
        emptyPackage.put("endpoints", List.of());

        ResponseEntity<Map<String, Object>> wiped =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(
                                Map.of(
                                        "document",
                                        emptyPackage,
                                        "strategy",
                                        "REPLACE",
                                        "importSettings",
                                        false,
                                        "resolutions",
                                        List.of()))
                        .retrieve()
                        .toEntity(JSON_MAP);
        assertThat(wiped.getStatusCode()).isEqualTo(HttpStatus.OK);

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

        ResponseEntity<MockEndpointResponse> gotA =
                adminClient()
                        .get()
                        .uri(endpointsBase() + "/" + endpointA)
                        .retrieve()
                        .toEntity(MockEndpointResponse.class);
        assertThat(gotA.getBody()).isNotNull();
        MockConfig.BodyRule restoredAssert =
                gotA.getBody().config().responses().stream()
                        .filter(b -> !b.isDefault())
                        .findFirst()
                        .orElseThrow()
                        .bodyRule();
        assertThat(restoredAssert.type()).isEqualTo(BodyMatchType.JSON_ASSERT);
        assertThat(restoredAssert.asserts()).hasSize(2);
        assertThat(restoredAssert.asserts().get(0).path()).isEqualTo("$.user");
        assertThat(restoredAssert.asserts().get(0).op()).isEqualTo(JsonAssertOp.EXISTS);
        assertThat(restoredAssert.asserts().get(1).path()).isEqualTo("$.id");
        assertThat(restoredAssert.asserts().get(1).op()).isEqualTo(JsonAssertOp.EQ);
        assertThat(restoredAssert.asserts().get(1).value()).isEqualTo("\"u1\"");

        ResponseEntity<MockEndpointResponse> gotB =
                adminClient()
                        .get()
                        .uri(endpointsBase() + "/" + endpointB)
                        .retrieve()
                        .toEntity(MockEndpointResponse.class);
        assertThat(gotB.getBody()).isNotNull();
        MockConfig.BodyRule restoredLegacy = gotB.getBody().config().responses().getFirst().bodyRule();
        assertThat(restoredLegacy.type()).isEqualTo(BodyMatchType.JSON_PATH);
        assertThat(restoredLegacy.value()).isEqualTo("$.legacy");
        assertThat(restoredLegacy.asserts()).isNull();

        Hit live =
                mockClient()
                        .post()
                        .uri(assertPath)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"user\":{\"name\":\"x\"},\"id\":\"u1\"}")
                        .exchange(
                                (req, res) ->
                                        new Hit(
                                                res.getStatusCode(),
                                                res.getHeaders().getFirst("Content-Type"),
                                                res.bodyTo(String.class)));
        assertThat(live.status().value()).isEqualTo(200);
        assertThat(live.body()).isEqualTo(matchBody);
    }

    /**
     * OR-05 / D-13: assertGroups survives export → REPLACE wipe → import on schemaVersion 1 and
     * live mock-plane OR dispatch hits when the second group matches.
     */
    @Test
    void jsonAssertGroupsRoundTrip() {
        String assertPath = "/imex-ag-" + UUID.randomUUID();
        String matchBody = "imex-groups-or-hit";

        MockConfig.BodyRule assertRule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        null,
                        null,
                        null,
                        List.of(
                                List.of(new MockConfig.BodyAssert("$.a", JsonAssertOp.EQ, "\"miss\"")),
                                List.of(
                                        new MockConfig.BodyAssert("$.b", JsonAssertOp.EXISTS, null),
                                        new MockConfig.BodyAssert("$.c", JsonAssertOp.NOT_EMPTY, null))), null);
        MockConfig.ResponseBranch matchBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        "match",
                        true,
                        null,
                        false,
                        null,
                        null,
                        assertRule,
                        200,
                        "text/plain",
                        null,
                        MockConfig.BodyMode.STATIC,
                        matchBody,
                        null,
                        null,
                        null,
                        null);
        MockConfig.ResponseBranch defaultBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        "default",
                        true,
                        null,
                        true,
                        null,
                        null,
                        null,
                        200,
                        "text/plain",
                        null,
                        MockConfig.BodyMode.STATIC,
                        "default",
                        null,
                        null,
                        null,
                        null);
        MockConfig assertConfig =
                new MockConfig("imex-json-assert-groups", List.of(matchBranch, defaultBranch), null, null, null, null, null);

        ResponseEntity<MockEndpointCreateResponse> created =
                adminClient()
                        .post()
                        .uri(endpointsBase())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(new CreateMockEndpointRequest("POST", assertPath, assertConfig, 5, true))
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
        assertThat(exported.getBody()).isNotNull();
        assertThat(exported.getBody().get("schemaVersion")).isEqualTo(1);

        Map<String, Object> emptyPackage = new HashMap<>();
        emptyPackage.put("schemaVersion", 1);
        emptyPackage.put("exportedAt", "2026-07-23T12:00:00Z");
        emptyPackage.put("endpoints", List.of());

        ResponseEntity<Map<String, Object>> wiped =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(
                                Map.of(
                                        "document",
                                        emptyPackage,
                                        "strategy",
                                        "REPLACE",
                                        "importSettings",
                                        false,
                                        "resolutions",
                                        List.of()))
                        .retrieve()
                        .toEntity(JSON_MAP);
        assertThat(wiped.getStatusCode()).isEqualTo(HttpStatus.OK);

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
                adminClient()
                        .get()
                        .uri(endpointsBase() + "/" + endpointId)
                        .retrieve()
                        .toEntity(MockEndpointResponse.class);
        assertThat(got.getBody()).isNotNull();
        MockConfig.BodyRule restored =
                got.getBody().config().responses().stream()
                        .filter(b -> !b.isDefault())
                        .findFirst()
                        .orElseThrow()
                        .bodyRule();
        assertThat(restored.type()).isEqualTo(BodyMatchType.JSON_ASSERT);
        assertThat(restored.asserts()).isNull();
        assertThat(restored.assertGroups()).hasSize(2);
        assertThat(restored.assertGroups().get(0).get(0).path()).isEqualTo("$.a");
        assertThat(restored.assertGroups().get(1)).hasSize(2);
        assertThat(restored.assertGroups().get(1).get(0).path()).isEqualTo("$.b");
        assertThat(restored.assertGroups().get(1).get(1).op()).isEqualTo(JsonAssertOp.NOT_EMPTY);

        Hit live =
                mockClient()
                        .post()
                        .uri(assertPath)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"b\":1,\"c\":\"x\"}")
                        .exchange(
                                (req, res) ->
                                        new Hit(
                                                res.getStatusCode(),
                                                res.getHeaders().getFirst("Content-Type"),
                                                res.bodyTo(String.class)));
        assertThat(live.status().value()).isEqualTo(200);
        assertThat(live.body()).isEqualTo(matchBody);
    }

    /** OR-05 / D-13 / T-19-04: malformed assertGroups (empty inner group) fails import fail-loud. */
    @Test
    void jsonAssertGroupsEmptyInnerGroupFailsImport() {
        String path = "/imex-ag-bad-" + UUID.randomUUID();
        String documentJson =
                """
                {
                  "schemaVersion": 1,
                  "exportedAt": "2026-08-03T12:00:00Z",
                  "endpoints": [
                    {
                      "id": "%s",
                      "method": "POST",
                      "path": "%s",
                      "priority": 5,
                      "enabled": true,
                      "config": {
                        "description": "empty inner assert group",
                        "responses": [
                          {
                            "id": "branch-match",
                            "name": "match",
                            "enabled": true,
                            "isDefault": false,
                            "statusCode": 200,
                            "contentType": "text/plain",
                            "bodyMode": "static",
                            "body": "matched",
                            "bodyRule": {
                              "type": "JSON_ASSERT",
                              "assertGroups": [
                                [{ "path": "$.a", "op": "EXISTS" }],
                                []
                              ]
                            }
                          },
                          {
                            "id": "branch-default",
                            "name": "default",
                            "enabled": true,
                            "isDefault": true,
                            "statusCode": 200,
                            "contentType": "text/plain",
                            "bodyMode": "static",
                            "body": "default"
                          }
                        ]
                      }
                    }
                  ]
                }
                """
                        .formatted(UUID.randomUUID(), path);

        ResponseEntity<Map<String, Object>> response =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON)
                        .body(
                                "{\"document\":"
                                        + documentJson
                                        + ",\"strategy\":\"REPLACE\",\"importSettings\":false,\"resolutions\":[]}")
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .body(res.bodyTo(JSON_MAP)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("code")).isEqualTo("IMEX_VALIDATION");
    }

    private Hit mockHit(String path) {
        return mockClient()
                .get()
                .uri(path)
                .exchange(
                        (req, res) ->
                                new Hit(
                                        res.getStatusCode(),
                                        res.getHeaders().getFirst("Content-Type"),
                                        res.bodyTo(String.class)));
    }

    private record Hit(org.springframework.http.HttpStatusCode status, String contentType, String body) {
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

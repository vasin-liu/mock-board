package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.MockEndpointResponse;
import com.mockboard.admin.dto.UpdateGlobalSettingsRequest;
import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.Test;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Wave 0 Nyquist skeleton for {@code /api/import-export} (D-18). Export cases encode D-01–D-04 /
 * IMEX-01 (green from 11-04). Preview cases encode D-05–D-07 / IMEX-03–04 (green from 11-05).
 * Import bodies stay RED until 11-06.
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

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }

    @Value("${local.server.port}")
    int port;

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
    void mergeAndReplace() throws IOException {
        String packageJson = loadFixture("imex/valid-minimal.json");
        ResponseEntity<Map> response =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"document\":"
                                + packageJson
                                + ",\"strategy\":\"MERGE\",\"importSettings\":false,\"resolutions\":[]}")
                        .retrieve()
                        .toEntity(Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
    }

    @Test
    void replaceRollback() {
        // RED until 11-06: assert REPLACE mid-batch failure leaves DB unchanged.
        ResponseEntity<Map> response =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"document\":{\"schemaVersion\":1,\"endpoints\":[]},"
                                + "\"strategy\":\"REPLACE\",\"importSettings\":false,\"resolutions\":[]}")
                        .retrieve()
                        .toEntity(Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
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

    @Test
    void preserveIdRoundTrip() throws IOException {
        String packageJson = loadFixture("imex/valid-minimal.json");
        ResponseEntity<Map> response =
                client.post()
                        .uri(imexBase() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"document\":"
                                + packageJson
                                + ",\"strategy\":\"MERGE\",\"importSettings\":false,\"resolutions\":[]}")
                        .retrieve()
                        .toEntity(Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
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

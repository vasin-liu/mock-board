package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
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
 * IMEX-01 (green from 11-04). Preview/import bodies assert success contracts and stay RED
 * (404 / missing route) until 11-05 / 11-06.
 *
 * <p><b>Seed UUID for conflict fixtures:</b> {@code 11111111-1111-4111-8111-111111111111} —
 * {@code conflict-id.json} uses this id; seed a local endpoint with the same UUID before
 * {@link #previewConflicts}. Seed path/method for PATH_METHOD conflict:
 * {@code GET /imex/seed-conflict} (see {@code conflict-path-method.json}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ImportExportApiTest {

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
        String conflictId = loadFixture("imex/conflict-id.json");
        ResponseEntity<Map> response =
                client.post()
                        .uri(imexBase() + "/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"document\":" + conflictId + ",\"strategy\":\"MERGE\"}")
                        .retrieve()
                        .toEntity(Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("conflicts")).isNotNull();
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
        var status =
                client.post()
                        .uri(imexBase() + "/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"document\":" + unsupported + ",\"strategy\":\"MERGE\"}")
                        .exchange((req, res) -> res.getStatusCode());

        assertThat(status).isEqualTo(HttpStatus.BAD_REQUEST);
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
        MockConfig config = new MockConfig("imex export seed", List.of(branch), null, null, null, null, null);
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

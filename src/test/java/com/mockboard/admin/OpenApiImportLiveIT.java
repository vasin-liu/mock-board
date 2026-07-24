package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.MockEndpointResponse;
import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ClassPathResource;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Failsafe IT for OAS-04 / D-21 / D-22: sample OAS → {@code /api/openapi/import} → mock-plane HTTP
 * hit (proves {@code RouteRegistry.rebuild()} after commit).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OpenApiImportLiveIT {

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

    private String openApiBase() {
        return "http://localhost:" + serverPort + "/api/openapi";
    }

    private String endpointsBase() {
        return "http://localhost:" + serverPort + "/api/endpoints";
    }

    @Test
    void importLiveHit() throws IOException {
        String content = loadFixture("openapi/petstore-mini.json");

        ResponseEntity<Map<String, Object>> preview = postPreview(content);
        assertThat(preview.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(preview.getBody()).isNotNull();

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> operations =
                (List<Map<String, Object>>) preview.getBody().get("operations");
        assertThat(operations).isNotNull().hasSizeGreaterThanOrEqualTo(2);

        List<Map<String, Object>> selections = selectionsForImport(operations);
        ResponseEntity<Map<String, Object>> imported = postImport(content, selections);
        assertThat(imported.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(imported.getBody()).isNotNull();
        int created = ((Number) imported.getBody().get("created")).intValue();
        int overwritten = ((Number) imported.getBody().get("overwritten")).intValue();
        assertThat(created + overwritten).isGreaterThanOrEqualTo(1);

        // OAS-02/OAS-04: MediaType example on GET /pets → LIVE body on mock plane (not admin only)
        Hit listPets = mockHit("GET", "/pets");
        assertThat(listPets.status().value()).isEqualTo(200);
        assertThat(listPets.contentType()).isNotNull().startsWith("application/json");
        assertThat(listPets.body()).contains("Fluffy").contains("pets");

        // Param path from fixture — concrete segment matches /pets/{id}
        Hit getPet = mockHit("GET", "/pets/1");
        assertThat(getPet.status().value()).isEqualTo(200);
        assertThat(getPet.contentType()).isNotNull().startsWith("application/json");
        assertThat(getPet.body()).contains("id").contains("name");
    }

    @Test
    void overwriteKeepsIdLive() {
        String path = "/oas-live-ow-" + UUID.randomUUID();
        String localBody = "{\"local\":\"before-overwrite\"}";
        SeededEndpoint seed = seedEndpoint("GET", path, UUID.randomUUID().toString(), localBody);

        Hit before = mockHit("GET", path);
        assertThat(before.status().value()).isEqualTo(200);
        assertThat(before.body()).isEqualTo(localBody);

        String importedExample = "{\"imported\":\"live-overwrite\"}";
        String doc = singleGetOpDocument(path, importedExample);
        ResponseEntity<Map<String, Object>> imported =
                postImport(doc, List.of(selection("GET " + path, true, "OVERWRITE")));

        assertThat(imported.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(imported.getBody()).isNotNull();
        assertThat(imported.getBody().get("overwritten")).isEqualTo(1);
        assertThat(imported.getBody().get("created")).isEqualTo(0);

        MockEndpointResponse after = getEndpoint(seed.id());
        assertThat(after.id()).isEqualTo(seed.id());
        assertThat(after.config().responses().getFirst().body()).contains("live-overwrite");

        Hit live = mockHit("GET", path);
        assertThat(live.status().value()).isEqualTo(200);
        assertThat(live.body()).contains("live-overwrite");
        assertThat(live.body()).doesNotContain("before-overwrite");
    }

    private List<Map<String, Object>> selectionsForImport(List<Map<String, Object>> operations) {
        List<Map<String, Object>> selections = new ArrayList<>();
        for (Map<String, Object> op : operations) {
            String key = String.valueOf(op.get("key"));
            boolean exists = Boolean.TRUE.equals(op.get("exists"));
            // File H2 may already hold /pets from prior runs — OVERWRITE so LIVE body is fixture
            selections.add(selection(key, true, exists ? "OVERWRITE" : null));
        }
        return selections;
    }

    private Hit mockHit(String method, String path) {
        RestClient.RequestHeadersSpec<?> spec =
                "POST".equalsIgnoreCase(method)
                        ? mockClient().post().uri(path)
                        : mockClient().get().uri(path);
        return spec.exchange(
                (req, res) ->
                        new Hit(
                                res.getStatusCode(),
                                res.getHeaders().getFirst("Content-Type"),
                                res.bodyTo(String.class)));
    }

    private ResponseEntity<Map<String, Object>> postPreview(String content) {
        return client.post()
                .uri(openApiBase() + "/preview")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON)
                .body(Map.of("content", content))
                .exchange(
                        (req, res) ->
                                ResponseEntity.status(res.getStatusCode())
                                        .body(res.bodyTo(JSON_MAP)));
    }

    private ResponseEntity<Map<String, Object>> postImport(
            String content, List<Map<String, Object>> selections) {
        Map<String, Object> body = new HashMap<>();
        body.put("content", content);
        body.put("selections", selections);
        return client.post()
                .uri(openApiBase() + "/import")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON)
                .body(body)
                .exchange(
                        (req, res) ->
                                ResponseEntity.status(res.getStatusCode())
                                        .body(res.bodyTo(JSON_MAP)));
    }

    private static Map<String, Object> selection(String key, boolean selected, String action) {
        Map<String, Object> row = new HashMap<>();
        row.put("key", key);
        row.put("selected", selected);
        if (action != null) {
            row.put("action", action);
        }
        return row;
    }

    private static String singleGetOpDocument(String path, String exampleJson) {
        return """
                {
                  "openapi": "3.0.3",
                  "info": { "title": "OpenAPI LiveIT", "version": "1.0.0" },
                  "paths": {
                    "%s": {
                      "get": {
                        "operationId": "liveOw",
                        "responses": {
                          "200": {
                            "description": "ok",
                            "content": {
                              "application/json": {
                                "example": %s
                              }
                            }
                          }
                        }
                      }
                    }
                  }
                }
                """
                .formatted(path, exampleJson);
    }

    private MockEndpointResponse getEndpoint(UUID id) {
        ResponseEntity<MockEndpointResponse> response =
                adminClient()
                        .get()
                        .uri(endpointsBase() + "/" + id)
                        .retrieve()
                        .toEntity(MockEndpointResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        return response.getBody();
    }

    private SeededEndpoint seedEndpoint(String method, String path, String branchId, String body) {
        MockConfig config = seedConfig("openapi live seed", branchId, body);
        CreateMockEndpointRequest request =
                new CreateMockEndpointRequest(method, path, config, 5, true);
        ResponseEntity<MockEndpointCreateResponse> created =
                adminClient()
                        .post()
                        .uri(endpointsBase())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).isNotNull();
        return new SeededEndpoint(created.getBody().endpoint().id(), path);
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

    private static String loadFixture(String classpath) throws IOException {
        return new ClassPathResource(classpath).getContentAsString(StandardCharsets.UTF_8);
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }

    private record Hit(HttpStatusCode status, String contentType, String body) {}

    private record SeededEndpoint(UUID id, String path) {}
}

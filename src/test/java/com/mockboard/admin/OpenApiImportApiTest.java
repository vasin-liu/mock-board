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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Admin OpenAPI import API tests (D-22 / OAS-01..05).
 *
 * <p>Preview (12-04): {@code POST /api/openapi/preview}. Import commit stubs stay 404 until 12-05.
 *
 * <p><b>Conflict seed path:</b> {@code GET /openapi/seed-conflict} — used by
 * {@link #conflictAnnotate}; document the same method+path in the preview fixture (JSON comments
 * forbidden).
 *
 * <p><b>SSRF spike (RESEARCH A1):</b> see
 * {@link com.mockboard.admin.openapi.OpenApiDocumentGateTest#readContentsMustNotNetworkOnExternalRef}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OpenApiImportApiTest {

    /** Documented method+path for conflict annotate (D-13). */
    static final String CONFLICT_METHOD = "GET";

    static final String CONFLICT_PATH = "/openapi/seed-conflict";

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

    private String openApiBase() {
        return "http://localhost:" + port + "/api/openapi";
    }

    private String endpointsBase() {
        return "http://localhost:" + port + "/api/endpoints";
    }

    @Test
    void previewPetstoreJson() throws IOException {
        int countBefore = endpointCount();
        String content = loadFixture("openapi/petstore-mini.json");

        ResponseEntity<Map<String, Object>> response = postPreview(content);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> operations = (List<Map<String, Object>>) body.get("operations");
        assertThat(operations).isNotNull().hasSizeGreaterThanOrEqualTo(2);
        assertThat(operations)
                .allSatisfy(
                        op -> {
                            assertThat(op.get("key")).asString().isNotBlank();
                            assertThat(op.get("method")).asString().isNotBlank();
                            assertThat(op.get("path")).asString().isNotBlank();
                            assertThat(op.get("statusCodes")).isInstanceOf(List.class);
                            assertThat((List<?>) op.get("statusCodes")).isNotEmpty();
                        });

        assertThat(endpointCount()).isEqualTo(countBefore);
    }

    @Test
    void previewPetstoreYaml() throws IOException {
        String content = loadFixture("openapi/petstore-mini.yaml");
        ResponseEntity<Map<String, Object>> response = postPreview(content);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> operations = (List<Map<String, Object>>) body.get("operations");
        assertThat(operations).isNotNull().hasSizeGreaterThanOrEqualTo(2);
    }

    @Test
    void rejectMalformed() {
        ResponseEntity<Map<String, Object>> response = postPreview("{not-json");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Map<String, Object> problem = response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.get("code")).isEqualTo("OAS_VALIDATION");
        assertThat(problem).doesNotContainKey("operations");
    }

    @Test
    void rejectSwagger2() throws IOException {
        String content = loadFixture("openapi/swagger2-petstore.json");
        ResponseEntity<Map<String, Object>> response = postPreview(content);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Map<String, Object> problem = response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.get("code")).isEqualTo("OAS_VALIDATION");
        assertThat(problem.get("detail").toString()).containsIgnoringCase("convert");
        assertThat(problem.get("detail").toString()).containsIgnoringCase("OpenAPI 3");
    }

    @Test
    void importSubset() throws IOException {
        String content = loadFixture("openapi/petstore-mini.json");
        assertThat(postImport(content).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void conflictSkipOverwrite() throws IOException {
        // Seed GET /openapi/seed-conflict before assert when 12-05 lands
        String content = loadFixture("openapi/petstore-mini.json");
        assertThat(postImport(content).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void rollbackOnFailure() throws IOException {
        String content = loadFixture("openapi/petstore-mini.json");
        assertThat(postImport(content).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void unsupportedWarnings() throws IOException {
        String content = loadFixture("openapi/with-callbacks-webhooks.yaml");
        ResponseEntity<Map<String, Object>> response = postPreview(content);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> warnings = (List<Map<String, Object>>) body.get("warnings");
        assertThat(warnings).isNotNull().isNotEmpty();

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> operations = (List<Map<String, Object>>) body.get("operations");
        assertThat(operations).isNotNull().isNotEmpty();
    }

    @Test
    void conflictAnnotate() {
        int countBefore = endpointCount();
        seedEndpoint(CONFLICT_METHOD, CONFLICT_PATH, UUID.randomUUID().toString(), "{\"local\":true}");

        String content =
                """
                {
                  "openapi": "3.0.3",
                  "info": { "title": "Conflict Seed", "version": "1.0.0" },
                  "paths": {
                    "/openapi/seed-conflict": {
                      "get": {
                        "operationId": "seedConflict",
                        "responses": {
                          "200": {
                            "description": "ok",
                            "content": {
                              "application/json": {
                                "example": { "ok": true }
                              }
                            }
                          }
                        }
                      }
                    }
                  }
                }
                """;

        ResponseEntity<Map<String, Object>> response = postPreview(content);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> operations = (List<Map<String, Object>>) body.get("operations");
        assertThat(operations).isNotNull().isNotEmpty();
        assertThat(operations)
                .anySatisfy(
                        op -> {
                            assertThat(op.get("method")).isEqualTo(CONFLICT_METHOD);
                            assertThat(op.get("path")).isEqualTo(CONFLICT_PATH);
                            assertThat(op.get("exists")).isEqualTo(true);
                            assertThat(op.get("defaultAction")).isEqualTo("SKIP");
                        });

        assertThat(endpointCount()).isEqualTo(countBefore + 1);
    }

    @Test
    void payloadTooLarge() {
        // D-20: UTF-8 length above ImexProperties.maxBytes (default 10 MiB)
        String huge = "x".repeat(10_485_761);
        ResponseEntity<Map<String, Object>> response = postPreview(huge);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Map<String, Object> problem = response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.get("code")).isEqualTo("PAYLOAD_TOO_LARGE");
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

    private ResponseEntity<Map<String, Object>> postImport(String content) {
        return client.post()
                .uri(openApiBase() + "/import")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON)
                .body(Map.of("content", content, "selections", Map.of()))
                .exchange(
                        (req, res) ->
                                ResponseEntity.status(res.getStatusCode())
                                        .body(res.bodyTo(JSON_MAP)));
    }

    private SeededEndpoint seedEndpoint(String method, String path, String branchId, String body) {
        MockConfig config = seedConfig("openapi conflict seed", branchId, body);
        CreateMockEndpointRequest request =
                new CreateMockEndpointRequest(method, path, config, 5, true);
        ResponseEntity<MockEndpointCreateResponse> created =
                client.post()
                        .uri(endpointsBase())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .toEntity(MockEndpointCreateResponse.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).isNotNull();
        return new SeededEndpoint(created.getBody().endpoint().id(), path);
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

    private record SeededEndpoint(UUID id, String path) {}
}

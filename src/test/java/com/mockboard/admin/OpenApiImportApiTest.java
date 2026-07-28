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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Admin OpenAPI import API tests (D-22 / OAS-01..05).
 *
 * <p>Preview (12-04): {@code POST /api/openapi/preview}. Import commit (12-05):
 * {@code POST /api/openapi/import} with selection filter + SKIP/OVERWRITE (D-13–D-16, D-21).
 *
 * <p><b>Conflict annotate:</b> seeds a unique {@code GET} path per run (file H2 accumulates), then
 * previews the same method+path (JSON comments forbidden).
 *
 * <p><b>SSRF spike (RESEARCH A1):</b> see
 * {@link com.mockboard.admin.openapi.OpenApiDocumentGateTest#readContentsMustNotNetworkOnExternalRef}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OpenApiImportApiTest {

    /** Documented method for conflict annotate (D-13); path is unique per run (file H2). */
    static final String CONFLICT_METHOD = "GET";

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP =
            new ParameterizedTypeReference<>() {
            };

    private static int mockPort;

    private static final String H2_MEM_URL =
            "jdbc:h2:mem:oas_import;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON";

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
        registry.add("spring.datasource.url", () -> H2_MEM_URL);
        registry.add("spring.flyway.placeholders.jsonFormat", () -> "FORMAT JSON");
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
    void importSubset() {
        String selectedPath = uniquePath("oas-subset-sel");
        String unselectedPath = uniquePath("oas-subset-skip");
        String content = twoGetOpsDocument(selectedPath, unselectedPath, "{\"subset\":true}", "{\"other\":true}");

        List<Map<String, Object>> selections = new ArrayList<>();
        selections.add(selection("GET " + selectedPath, true, null));
        selections.add(selection("GET " + unselectedPath, false, null));

        int countBefore = endpointCount();
        ResponseEntity<Map<String, Object>> response = postImport(content, selections);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();
        // created for new selected; unselected ops are ignored (not conflict-skipped)
        assertThat(body.get("created")).isEqualTo(1);
        assertThat(body.get("overwritten")).isEqualTo(0);
        assertThat(body.get("skipped")).isEqualTo(0);

        assertThat(endpointCount()).isEqualTo(countBefore + 1);
        assertThat(findEndpoints("GET", selectedPath)).hasSize(1);
        MockEndpointResponse created = findEndpoints("GET", selectedPath).getFirst();
        assertThat(created.config()).isNotNull();
        assertThat(created.config().responses()).isNotEmpty();
        assertThat(created.config().responses().getFirst().body()).contains("subset");

        assertThat(findEndpoints("GET", unselectedPath)).isEmpty();
    }

    @Test
    void conflictSkipOverwrite() {
        // SKIP leaves prior body (D-13); unselected not involved
        String skipPath = uniquePath("oas-conflict-skip");
        String localSkipBody = "{\"local\":\"skip\"}";
        SeededEndpoint skipSeed =
                seedEndpoint(CONFLICT_METHOD, skipPath, UUID.randomUUID().toString(), localSkipBody);
        String skipDoc =
                singleGetOpDocument(skipPath, "{\"imported\":\"skip\"}");

        ResponseEntity<Map<String, Object>> skipResponse =
                postImport(skipDoc, List.of(selection("GET " + skipPath, true, "SKIP")));

        assertThat(skipResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(skipResponse.getBody()).isNotNull();
        assertThat(skipResponse.getBody().get("created")).isEqualTo(0);
        assertThat(skipResponse.getBody().get("overwritten")).isEqualTo(0);
        assertThat(skipResponse.getBody().get("skipped")).isEqualTo(1);

        MockEndpointResponse afterSkip = getEndpoint(skipSeed.id());
        assertThat(afterSkip.id()).isEqualTo(skipSeed.id());
        assertThat(afterSkip.config().responses().getFirst().body()).isEqualTo(localSkipBody);

        // OVERWRITE replaces config and keeps UUID (D-14, D-15)
        String owPath = uniquePath("oas-conflict-ow");
        String localOwBody = "{\"local\":\"ow\"}";
        SeededEndpoint owSeed =
                seedEndpoint(CONFLICT_METHOD, owPath, UUID.randomUUID().toString(), localOwBody);
        String owDoc = singleGetOpDocument(owPath, "{\"imported\":\"overwrite\"}");

        ResponseEntity<Map<String, Object>> owResponse =
                postImport(owDoc, List.of(selection("GET " + owPath, true, "OVERWRITE")));

        assertThat(owResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(owResponse.getBody()).isNotNull();
        assertThat(owResponse.getBody().get("created")).isEqualTo(0);
        assertThat(owResponse.getBody().get("overwritten")).isEqualTo(1);
        assertThat(owResponse.getBody().get("skipped")).isEqualTo(0);

        MockEndpointResponse afterOw = getEndpoint(owSeed.id());
        assertThat(afterOw.id()).isEqualTo(owSeed.id());
        assertThat(afterOw.config().responses().getFirst().body()).contains("overwrite");
    }

    @Test
    void overwriteRejectsWhenMultipleLocalsShareMethodPath() {
        // OAS WR-01 / D-07: two locals same method+path → OVERWRITE must 400, not silent getFirst()
        String path = uniquePath("oas-multi-ow");
        seedEndpoint(CONFLICT_METHOD, path, UUID.randomUUID().toString(), "{\"one\":1}");
        seedEndpoint(CONFLICT_METHOD, path, UUID.randomUUID().toString(), "{\"two\":2}");
        assertThat(findEndpoints(CONFLICT_METHOD, path)).hasSize(2);

        String doc = singleGetOpDocument(path, "{\"imported\":true}");
        ResponseEntity<Map<String, Object>> response =
                postImport(doc, List.of(selection("GET " + path, true, "OVERWRITE")));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Map<String, Object> problem = response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.get("code")).isEqualTo("OAS_VALIDATION");
        assertThat(findEndpoints(CONFLICT_METHOD, path)).hasSize(2);
    }

    @Test
    void rollbackOnFailure() {
        // First op valid; second path fails PathPatternClassifier (unclosed '{') → whole batch
        // rolls back (D-16). Same validate-before-write chain as BranchConfigValidator.
        String okPath = uniquePath("oas-rb-ok");
        String badPath = "/openapi/rb-bad-" + UUID.randomUUID() + "-{";
        String content =
                twoGetOpsDocument(okPath, badPath, "{\"ok\":true}", "{\"bad\":true}");

        int countBefore = endpointCount();
        ResponseEntity<Map<String, Object>> response =
                postImport(
                        content,
                        List.of(
                                selection("GET " + okPath, true, null),
                                selection("GET " + badPath, true, null)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Map<String, Object> problem = response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.get("code")).isIn("IMEX_VALIDATION", "OAS_VALIDATION");

        assertThat(endpointCount()).isEqualTo(countBefore);
        assertThat(findEndpoints("GET", okPath)).isEmpty();
        assertThat(findEndpoints("GET", badPath)).isEmpty();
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
        String conflictPath = uniquePath("openapi/seed-conflict");
        int countBefore = endpointCount();
        seedEndpoint(CONFLICT_METHOD, conflictPath, UUID.randomUUID().toString(), "{\"local\":true}");

        String content =
                """
                {
                  "openapi": "3.0.3",
                  "info": { "title": "Conflict Seed", "version": "1.0.0" },
                  "paths": {
                    "%s": {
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
                """
                        .formatted(conflictPath);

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
                            assertThat(op.get("path")).isEqualTo(conflictPath);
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

    private static String uniquePath(String prefix) {
        return "/" + prefix + "-" + UUID.randomUUID();
    }

    private static String singleGetOpDocument(String path, String exampleJson) {
        return twoGetOpsDocument(path, uniquePath("oas-unused"), exampleJson, "{}");
    }

    private static String twoGetOpsDocument(
            String pathA, String pathB, String exampleA, String exampleB) {
        return """
                {
                  "openapi": "3.0.3",
                  "info": { "title": "OpenAPI Import ApiTest", "version": "1.0.0" },
                  "paths": {
                    "%s": {
                      "get": {
                        "operationId": "opA",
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
                    },
                    "%s": {
                      "get": {
                        "operationId": "opB",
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
                .formatted(pathA, exampleA, pathB, exampleB);
    }

    private List<MockEndpointResponse> findEndpoints(String method, String path) {
        ResponseEntity<MockEndpointResponse[]> response =
                client.get().uri(endpointsBase()).retrieve().toEntity(MockEndpointResponse[].class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        return java.util.Arrays.stream(response.getBody())
                .filter(ep -> method.equals(ep.method()) && path.equals(ep.path()))
                .toList();
    }

    private MockEndpointResponse getEndpoint(UUID id) {
        ResponseEntity<MockEndpointResponse> response =
                client.get()
                        .uri(endpointsBase() + "/" + id)
                        .retrieve()
                        .toEntity(MockEndpointResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        return response.getBody();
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

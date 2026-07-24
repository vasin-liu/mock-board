package com.mockboard.admin;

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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Admin OpenAPI import API Nyquist stubs (D-22 / OAS-01..05).
 *
 * <p>Wave 0: endpoints under {@code /api/openapi} do not exist yet — methods assert
 * {@link HttpStatus#NOT_FOUND} until plans 12-04/12-05 turn them GREEN.
 *
 * <p><b>SSRF spike (RESEARCH A1):</b> {@code OpenAPIParser#readContents} must not fetch
 * network on external {@code $ref}; harden in 12-02/12-04 (see
 * {@link com.mockboard.admin.openapi.OpenApiDocumentGateTest#readContentsMustNotNetworkOnExternalRef}).
 *
 * <p>Conflict seed (when implemented): method+path {@code GET /openapi/seed-conflict} —
 * document in fixture javadoc; JSON comments forbidden.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OpenApiImportApiTest {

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

    @Test
    void previewPetstoreJson() throws IOException {
        String content = loadFixture("openapi/petstore-mini.json");
        assertThat(postPreview(content).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void previewPetstoreYaml() throws IOException {
        String content = loadFixture("openapi/petstore-mini.yaml");
        assertThat(postPreview(content).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void rejectMalformed() {
        assertThat(postPreview("{not-json").getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void rejectSwagger2() throws IOException {
        String content = loadFixture("openapi/swagger2-petstore.json");
        assertThat(postPreview(content).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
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
        assertThat(postPreview(content).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void payloadTooLarge() {
        // D-20: oversized body → PAYLOAD_TOO_LARGE once gate ships (12-02/12-04)
        String huge = "x".repeat(64);
        assertThat(postPreview(huge).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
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
}

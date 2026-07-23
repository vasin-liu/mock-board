package com.mockboard.admin;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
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
 * Wave 0 Nyquist skeleton for {@code /api/import-export} (D-18). Named methods encode RED
 * expectations until plans 11-04..11-06 implement the controller/service. Bodies assert success
 * contracts and will fail (404 / missing route) until those waves green them.
 *
 * <p><b>Seed UUID for conflict fixtures:</b> {@code 11111111-1111-4111-8111-111111111111} —
 * {@code conflict-id.json} uses this id; seed a local endpoint with the same UUID before
 * {@link #previewConflicts}. Seed path/method for PATH_METHOD conflict:
 * {@code GET /imex/seed-conflict} (see {@code conflict-path-method.json}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ImportExportApiTest {

    private static int mockPort;

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }

    @Value("${local.server.port}")
    int port;

    private final RestClient client = RestClient.create();

    private String base() {
        return "http://localhost:" + port + "/api/import-export";
    }

    @Test
    void exportIncludesSchemaVersion() {
        ResponseEntity<Map> response =
                client.post()
                        .uri(base() + "/export")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("includeSettings", true))
                        .retrieve()
                        .toEntity(Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("schemaVersion")).isEqualTo(1);
    }

    @Test
    void exportAnonymize() {
        ResponseEntity<Map> response =
                client.post()
                        .uri(base() + "/export")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("anonymize", true))
                        .retrieve()
                        .toEntity(Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("schemaVersion")).isEqualTo(1);
    }

    @Test
    void previewConflicts() throws IOException {
        String conflictId = loadFixture("imex/conflict-id.json");
        ResponseEntity<Map> response =
                client.post()
                        .uri(base() + "/preview")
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
                        .uri(base() + "/import")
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
                        .uri(base() + "/import")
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
                        .uri(base() + "/preview")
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
                        .uri(base() + "/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"document\":"
                                + packageJson
                                + ",\"strategy\":\"MERGE\",\"importSettings\":false,\"resolutions\":[]}")
                        .retrieve()
                        .toEntity(Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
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
}

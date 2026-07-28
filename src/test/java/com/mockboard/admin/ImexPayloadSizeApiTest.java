package com.mockboard.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.client.RestClient;

/**
 * Early Content-Length gate (D-03/D-04) with lowered {@code mock.imex.max-bytes}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = "mock.imex.max-bytes=512")
class ImexPayloadSizeApiTest {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP =
            new ParameterizedTypeReference<>() {};

    private static int mockPort;

    private static final String H2_MEM_URL =
            "jdbc:h2:mem:imex_payload;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON";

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

    @Test
    void previewRejectsOversizedContentLength() {
        // Body larger than 512 bytes → RestClient sets Content-Length → interceptor rejects
        String fat = "x".repeat(600);
        String json = "{\"document\":{\"schemaVersion\":1,\"endpoints\":[]},\"strategy\":\"MERGE\",\"pad\":\""
                + fat
                + "\"}";
        assertThat(json.getBytes(StandardCharsets.UTF_8).length).isGreaterThan(512);

        ResponseEntity<Map<String, Object>> response =
                client.post()
                        .uri("http://localhost:" + port + "/api/import-export/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PROBLEM_JSON)
                        .body(json)
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .body(res.bodyTo(JSON_MAP)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("code")).isEqualTo("PAYLOAD_TOO_LARGE");
    }

    @Test
    void openApiPreviewRejectsOversizedContentLength() {
        String fat = "x".repeat(600);
        String json = "{\"content\":\"" + fat + "\"}";
        assertThat(json.getBytes(StandardCharsets.UTF_8).length).isGreaterThan(512);

        ResponseEntity<Map<String, Object>> response =
                client.post()
                        .uri("http://localhost:" + port + "/api/openapi/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PROBLEM_JSON)
                        .body(json)
                        .exchange(
                                (req, res) ->
                                        ResponseEntity.status(res.getStatusCode())
                                                .body(res.bodyTo(JSON_MAP)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("code")).isEqualTo("PAYLOAD_TOO_LARGE");
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}

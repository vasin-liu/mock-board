package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.MockEndpointResponse;
import com.mockboard.domain.MockConfig;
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

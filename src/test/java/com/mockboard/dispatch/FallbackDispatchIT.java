package com.mockboard.dispatch;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.UpdateGlobalSettingsRequest;
import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * MATCH-07 — three-tier fallback: scored match → catchall mock → global settings → fixed 404 JSON.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FallbackDispatchIT {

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

    private RestClient adminClient() {
        return RestClient.create("http://localhost:" + serverPort);
    }

    private RestClient mockClient() {
        return RestClient.create("http://localhost:" + mockPort);
    }

    @Test
    void default404JsonWhenNothingConfigured() {
        String path = "/no-such-" + UUID.randomUUID();
        Probe probe = mockClient().get().uri(path)
                .exchange((req, res) -> new Probe(res.getStatusCode(), res.bodyTo(JSON_MAP)));

        assertThat(probe.status().value()).isEqualTo(404);
        assertThat(probe.body()).containsEntry("error", "no mock matched");
        assertThat(probe.body()).containsEntry("method", "GET");
        assertThat(probe.body()).containsEntry("path", path);
    }

    @Test
    void globalFallbackSettingsOverride404() {
        UpdateGlobalSettingsRequest settings = new UpdateGlobalSettingsRequest(
                503, "{\"err\":\"down\"}", "application/json");
        adminClient().put().uri("/api/settings").body(settings).retrieve().toBodilessEntity();

        String path = "/no-such-" + UUID.randomUUID();
        Hit hit = mockClient().get().uri(path)
                .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(503);
        assertThat(hit.body()).isEqualTo("{\"err\":\"down\"}");
    }

    @Test
    void catchallMockBeatsGlobalSettings() {
        UpdateGlobalSettingsRequest settings = new UpdateGlobalSettingsRequest(
                503, "{\"err\":\"down\"}", "application/json");
        adminClient().put().uri("/api/settings").body(settings).retrieve().toBodilessEntity();

        String catchallPath = "/catchall-" + UUID.randomUUID();
        CreateMockEndpointRequest catchall = new CreateMockEndpointRequest(
                "ANY",
                "/**",
                new MockConfig(null, "{\"catch\":\"all\"}", "application/json"),
                99,
                true);
        adminClient().post().uri("/api/endpoints").body(catchall).retrieve().toBodilessEntity();

        Hit hit = mockClient().get().uri(catchallPath)
                .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("{\"catch\":\"all\"}");
    }

    @Test
    void specificMockBeatsCatchall() {
        String specificPath = "/specific-" + UUID.randomUUID();
        adminClient().post()
                .uri("/api/endpoints")
                .body(new CreateMockEndpointRequest(
                        "ANY",
                        "/**",
                        new MockConfig(null, "{\"catch\":\"all\"}", "application/json"),
                        99,
                        true))
                .retrieve()
                .toBodilessEntity();

        adminClient().post()
                .uri("/api/endpoints")
                .body(new CreateMockEndpointRequest(
                        "GET",
                        specificPath,
                        new MockConfig(null, "{\"specific\":true}", "application/json"),
                        5,
                        true))
                .retrieve()
                .toBodilessEntity();

        Hit hit = mockClient().get().uri(specificPath)
                .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("{\"specific\":true}");
    }

    private record Probe(HttpStatusCode status, Map<String, Object> body) {
    }

    private record Hit(HttpStatusCode status, String body) {
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

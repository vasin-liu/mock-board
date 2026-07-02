package com.mockboard;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * D-09/D-11: End-to-end chimney on real PostgreSQL — Flyway migrate, admin API persist, mock
 * plane dispatch. Uses {@code postgres:16-alpine} Testcontainers with {@code @ServiceConnection}
 * (no hand-written JDBC URL). Class name {@code *IT} routes through Failsafe ({@code mvn verify}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@ActiveProfiles("postgres")
class PostgresSmokeIT {

    private static int mockPort;

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void pgOverrides(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
        registry.add("spring.flyway.placeholders.jsonFormat", () -> "");
        // Test-only: expose db component on aggregate health without changing production YAML (ASVS).
        registry.add("management.endpoint.health.show-components", () -> "always");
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
    void createEndpointOnPostgresAndDispatch() {
        String path = "/pg-smoke-" + UUID.randomUUID();
        MockConfig config = new MockConfig("pg smoke", "ok", "text/plain");
        CreateMockEndpointRequest request = new CreateMockEndpointRequest("GET", path, config, 5, true);
        MockEndpointCreateResponse created =
                adminClient().post().uri("/api/endpoints").body(request).retrieve().body(MockEndpointCreateResponse.class);
        assertThat(created).isNotNull();
        assertThat(created.endpoint()).isNotNull();
        assertThat(created.endpoint().id()).isNotNull();

        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("ok");
    }

    /** D-17: standard Actuator {@code DataSourceHealthIndicator} reflects DB UP on PostgreSQL. */
    @Test
    void actuatorHealthReportsUpOnPostgres() {
        ResponseEntity<String> response =
                adminClient().get().uri("/actuator/health").retrieve().toEntity(String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).contains("\"status\":\"UP\"");
        assertThat(response.getBody()).contains("\"db\"");
        assertThat(response.getBody()).contains("\"db\":{\"status\":\"UP\"");
    }

    private record Hit(HttpStatusCode status, String body) {}

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

package com.mockboard;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Success criterion 1: the application boots on JDK 21 + Spring Boot 4.1 and
 * {@code GET /actuator/health} returns HTTP 200 with {@code "status":"UP"}.
 *
 * <p>Uses a real embedded server ({@code RANDOM_PORT}) plus {@link RestClient} rather than
 * MockMvc — Spring Boot 4 modularized the MockMvc test auto-configuration out of
 * {@code spring-boot-starter-test}, so the port-based approach keeps the test dependency-light.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class HealthCheckTest {

    @Value("${local.server.port}")
    int port;

    /** D-04 dispatch-plane port key — only present once application.yml is wired. */
    @Value("${mock.port}")
    int mockPort;

    @Test
    void healthEndpointReportsUp() {
        RestClient client = RestClient.create();
        ResponseEntity<String> response = client.get()
                .uri("http://localhost:" + port + "/actuator/health")
                .retrieve()
                .toEntity(String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).contains("\"status\":\"UP\"");
    }

    @Test
    void reservedMockPortIsConfigured() {
        // Proves application.yml (not Spring Boot defaults) is in effect: the D-04
        // dispatch-plane port key resolves to 8081.
        assertThat(mockPort).isEqualTo(8081);
    }
}

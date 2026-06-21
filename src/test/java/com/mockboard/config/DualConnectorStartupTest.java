package com.mockboard.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Proves the app starts on TWO ports (D-04): the management plane (server.port, RANDOM_PORT here)
 * serves {@code /actuator/health}, and the reserved dispatch-plane port (mock.port) accepts a TCP
 * connection. Phase 1 asserts only that the second port is LISTENING — not any route behavior,
 * since nothing is mounted on it until Phase 2.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DualConnectorStartupTest {

    private static int mockPort;

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }

    @Value("${local.server.port}")
    int serverPort;

    @Test
    void managementPortServesHealth() {
        ResponseEntity<String> response = RestClient.create().get()
                .uri("http://localhost:" + serverPort + "/actuator/health")
                .retrieve()
                .toEntity(String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).contains("\"status\":\"UP\"");
    }

    @Test
    void reservedMockPortIsListening() {
        assertThat(mockPort).isNotEqualTo(serverPort);
        assertThatCode(() -> {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress("localhost", mockPort), 2000);
            }
        }).doesNotThrowAnyException();
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

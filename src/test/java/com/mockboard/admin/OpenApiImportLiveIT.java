package com.mockboard.admin;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.ServerSocket;

/**
 * Failsafe IT for OAS-04 / LIVE-01: sample OAS → {@code /api/openapi/import} → mock-plane HTTP hit.
 *
 * <p>Wave 0 stub — aborts until plan 12-08 implements the live journey.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OpenApiImportLiveIT {

    private static int mockPort;

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }

    @Value("${local.server.port}")
    int serverPort;

    @Test
    void importPetstoreThenMockPlaneHit() {
        Assumptions.abort(
                "OpenAPI import → mock-plane LIVE journey not implemented until plan 12-08 "
                        + "(admin="
                        + serverPort
                        + ", mock="
                        + mockPort
                        + ")");
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

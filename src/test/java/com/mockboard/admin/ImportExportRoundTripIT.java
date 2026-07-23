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
 * Failsafe IT stub for SC-6 / D-17 journey: export → wipe → import → mock-plane hit.
 * Compiles and is discovered by failsafe ({@code *IT}); aborted until plan 11-09 greens the
 * full round-trip against live admin + mock planes.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ImportExportRoundTripIT {

    private static int mockPort;

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }

    @Value("${local.server.port}")
    int serverPort;

    @Test
    void exportWipeImportMockHit() {
        Assumptions.assumeTrue(
                false,
                "Pending until 11-09: export → clear → import → mock-plane hit (SC-6 / D-17)");
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

package com.mockboard.dispatch;

import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.repository.GlobalSettingsRepository;
import com.mockboard.repository.MockEndpointRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatusCode;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Success Criterion 3 — control/dispatch plane isolation (RED until 02-03).
 *
 * <p>The admin control plane ({@code GET /api/endpoints}) must be physically unreachable on
 * {@code mock.port}: a request for that path on the mock connector must resolve through the
 * catch-all dispatcher and return the fixed D-03 404 JSON, never the admin endpoint list.
 * This encodes the port-isolation control (T-02-01) implemented by the dispatch filter in 02-03.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PlaneIsolationIT {

    private static int mockPort;

    @Autowired
    MockEndpointRepository repository;

    @Autowired
    GlobalSettingsRepository globalSettingsRepository;

    @Autowired
    RouteRegistry routeRegistry;

    @BeforeEach
    void prepareMissPathBaseline() {
        repository.findAll().stream()
                .filter(
                        e ->
                                ("ANY".equals(e.getMethod()) && "/**".equals(e.getPath()))
                                        || "/api/endpoints".equals(e.getPath()))
                .forEach(repository::delete);
        globalSettingsRepository.findById(1L).ifPresent(
                settings -> {
                    settings.setFallbackStatus(null);
                    settings.setFallbackBody(null);
                    settings.setFallbackContentType(null);
                    globalSettingsRepository.save(settings);
                });
        routeRegistry.rebuild();
    }

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }

    @Value("${local.server.port}")
    int serverPort;

    private RestClient mockClient() {
        return RestClient.create("http://localhost:" + mockPort);
    }

    @Test
    void adminApiIsNotExposedOnMockPort() {
        // Read the raw body as a string: today the mock port wrongly serves the admin LIST
        // (a JSON array), so the status assertion below fails cleanly (RED) without a parser
        // error. Once 02-03 lands, this returns the D-03 mock-miss JSON object.
        Probe probe = mockClient().get().uri("/api/endpoints")
                .exchange((req, res) -> new Probe(res.getStatusCode(), res.bodyTo(String.class)));

        // Must be the mock-plane miss, NOT a 200 admin list.
        assertThat(probe.status().value()).isEqualTo(404);
        assertThat(probe.body()).isNotNull();
        assertThat(probe.body()).contains("no mock matched");
    }

    private record Probe(HttpStatusCode status, String body) {
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

package com.mockboard.dispatch;

import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.repository.GlobalSettingsRepository;
import com.mockboard.repository.MockEndpointRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Dual-port dispatch contract (RED until 02-03 lands the {@code MockDispatchFilter}).
 *
 * <p>Asserts the two halves of the mock-plane behaviour over real HTTP on {@code mock.port}:
 * <ul>
 *   <li>a seeded route ({@code GET /hello}) is reachable and returns 200 (RESP-04 plumbing —
 *       the seed has a null body, so only status is asserted per RESEARCH Open Question 1);</li>
 *   <li>an unknown path returns the fixed D-03 mock-miss JSON {@code {error,method,path}} with
 *       {@code error == "no mock matched"} — deliberately NOT an RFC 7807 ProblemDetail.</li>
 * </ul>
 * These assertions fail today (no dispatch filter exists), which is the intended RED baseline.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MockDispatchIT {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP =
            new ParameterizedTypeReference<>() {
            };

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
                .filter(e -> "ANY".equals(e.getMethod()) && "/**".equals(e.getPath()))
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
    void seededRouteHitReturns200OnMockPort() {
        HttpStatusCode status = mockClient().get().uri("/hello")
                .exchange((req, res) -> res.getStatusCode());

        assertThat(status.value()).isEqualTo(200);
    }

    @Test
    void unknownPathReturnsFixed404Json() {
        String path = "/no-such-mock-" + UUID.randomUUID();
        Probe probe = mockClient().get().uri(path)
                .exchange((req, res) -> new Probe(res.getStatusCode(), res.bodyTo(JSON_MAP)));

        assertThat(probe.status().value()).isEqualTo(404);
        assertThat(probe.body()).isNotNull();
        assertThat(probe.body()).containsEntry("error", "no mock matched");
        assertThat(probe.body()).containsKey("method");
        assertThat(probe.body()).containsKey("path");
        assertThat(probe.body().get("path")).isEqualTo(path);
    }

    private record Probe(HttpStatusCode status, Map<String, Object> body) {
    }

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

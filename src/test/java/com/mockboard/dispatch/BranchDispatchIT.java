package com.mockboard.dispatch;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.QueryMatchType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * RESP-01/02/03 — mock plane returns branch-selected status, body, and response headers.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BranchDispatchIT {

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
    void multiBranchQueryHit() {
        String path = "/branch-demo-" + UUID.randomUUID();
        MockConfig.ResponseBranch branchA =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        null,
                        false,
                        List.of(new MockConfig.QueryRule("a", QueryMatchType.EXACT, "1")),
                        null,
                        null,
                        200,
                        "text/plain",
                        null,
                        "A");
        MockConfig.ResponseBranch branchB =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        null,
                        true,
                        null,
                        null,
                        null,
                        200,
                        "text/plain",
                        null,
                        "default");
        postEndpointWithBranches("GET", path, List.of(branchA, branchB));

        Hit withQuery =
                mockClient().get().uri(uri -> uri.path(path).queryParam("a", "1").build())
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(withQuery.status().value()).isEqualTo(200);
        assertThat(withQuery.body()).isEqualTo("A");

        Hit withoutQuery =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(withoutQuery.status().value()).isEqualTo(200);
        assertThat(withoutQuery.body()).isEqualTo("default");
    }

    @Test
    void statusCodeFromBranch() {
        String path = "/status-branch-" + UUID.randomUUID();
        MockConfig.ResponseBranch notFoundBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        null,
                        false,
                        List.of(new MockConfig.QueryRule("mode", QueryMatchType.EXACT, "missing")),
                        null,
                        null,
                        404,
                        "application/json",
                        null,
                        "{\"error\":\"not found\"}");
        MockConfig.ResponseBranch defaultBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        null,
                        true,
                        null,
                        null,
                        null,
                        200,
                        "application/json",
                        null,
                        "{\"ok\":true}");
        postEndpointWithBranches("GET", path, List.of(notFoundBranch, defaultBranch));

        Hit hit =
                mockClient().get().uri(uri -> uri.path(path).queryParam("mode", "missing").build())
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(404);
        assertThat(hit.body()).isEqualTo("{\"error\":\"not found\"}");
    }

    @Test
    void responseHeaders() {
        String path = "/headers-branch-" + UUID.randomUUID();
        List<MockConfig.ResponseHeader> headers =
                List.of(
                        new MockConfig.ResponseHeader("Set-Cookie", "sid=1"),
                        new MockConfig.ResponseHeader("Set-Cookie", "sid=2"),
                        new MockConfig.ResponseHeader("X-Custom", "ok"));
        MockConfig.ResponseBranch branch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        null,
                        true,
                        null,
                        null,
                        null,
                        200,
                        "text/plain",
                        headers,
                        "ok");
        postEndpointWithBranches("GET", path, List.of(branch));

        HeaderProbe probe =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new HeaderProbe(res.getStatusCode(), res.getHeaders()));

        assertThat(probe.status().value()).isEqualTo(200);
        assertThat(probe.headers().get("Set-Cookie")).containsExactly("sid=1", "sid=2");
        assertThat(probe.headers().getFirst("X-Custom")).isEqualTo("ok");
    }

    @Test
    void disabledBranchSkipped() {
        String path = "/disabled-branch-" + UUID.randomUUID();
        MockConfig.ResponseBranch disabledBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        false,
                        null,
                        false,
                        List.of(new MockConfig.QueryRule("a", QueryMatchType.EXACT, "1")),
                        null,
                        null,
                        200,
                        "text/plain",
                        null,
                        "disabled-hit");
        MockConfig.ResponseBranch defaultBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        null,
                        true,
                        null,
                        null,
                        null,
                        200,
                        "text/plain",
                        null,
                        "default-only");
        postEndpointWithBranches("GET", path, List.of(disabledBranch, defaultBranch));

        Hit hit =
                mockClient().get().uri(uri -> uri.path(path).queryParam("a", "1").build())
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("default-only");
    }

    private void postEndpointWithBranches(String method, String path, List<MockConfig.ResponseBranch> branches) {
        MockConfig config = new MockConfig(null, branches, null, null, null, null, null);
        CreateMockEndpointRequest request = new CreateMockEndpointRequest(method, path, config, 5, true);
        MockEndpointCreateResponse created =
                adminClient().post().uri("/api/endpoints").body(request).retrieve().body(MockEndpointCreateResponse.class);
        assertThat(created).isNotNull();
        assertThat(created.endpoint()).isNotNull();
    }

    private record Hit(HttpStatusCode status, String body) {}

    private record HeaderProbe(HttpStatusCode status, HttpHeaders headers) {}

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

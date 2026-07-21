package com.mockboard.dispatch;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.MockEndpointResponse;
import com.mockboard.admin.dto.UpdateMockEndpointRequest;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * DYN-03/05/06 — mock-plane script dispatch: context echo, status override, live reload, failure + log.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ScriptDispatchIT {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP =
            new ParameterizedTypeReference<>() {};

    private static int mockPort;

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
        registry.add("mock.script.timeout-ms", () -> 10_000);
        registry.add("mock.logs.flush-interval-ms", () -> 50);
        registry.add("mock.logs.batch-size", () -> 1);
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
    void echoContext() {
        String path = "/script-echo-" + UUID.randomUUID();
        String script =
                """
                return {
                  body: {
                    queryId: request.query.id,
                    auth: request.header('Authorization'),
                    userId: request.body && request.body.user ? request.body.user.id : null,
                    urlUser: request.urlParams.id
                  }
                };
                """;
        postEndpointWithBranches("POST", path, List.of(scriptBranch(script)));

        Map<String, Object> body =
                mockClient()
                        .post()
                        .uri(uri -> uri.path(path).queryParam("id", "42").build())
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer tok")
                        .body("{\"user\":{\"id\":\"u99\"}}")
                        .retrieve()
                        .body(JSON_MAP);

        assertThat(body).isNotNull();
        assertThat(body.get("queryId")).isEqualTo("42");
        assertThat(body.get("auth")).isEqualTo("Bearer tok");
        assertThat(body.get("userId")).isEqualTo("u99");
    }

    @Test
    void echoContextUrlParam() {
        String path = "/users/{id}";
        String script =
                "return { body: { userId: request.urlParams.id } };";
        postEndpointWithBranches("GET", path, List.of(scriptBranch(script)));

        Map<String, Object> body =
                mockClient().get().uri("/users/alice").retrieve().body(JSON_MAP);

        assertThat(body).isNotNull();
        assertThat(body.get("userId")).isEqualTo("alice");
    }

    @Test
    void statusOverride() {
        String path = "/script-status-" + UUID.randomUUID();
        postEndpointWithBranches(
                "GET", path, List.of(scriptBranch("return { status: 201, body: 'created' };")));

        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(201);
        assertThat(hit.body()).isEqualTo("created");
    }

    @Test
    void scriptLiveReload() {
        String path = "/script-reload-" + UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        MockConfig.ResponseBranch branch =
                new MockConfig.ResponseBranch(
                        branchId,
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
                        MockConfig.BodyMode.SCRIPT,
                        "return { body: { msg: 'v1' } };",
                        null,
                null,
                null,
                null);
        MockEndpointCreateResponse created = postEndpointWithBranchesReturning("GET", path, List.of(branch));

        Map<String, Object> first =
                mockClient().get().uri(path).retrieve().body(JSON_MAP);
        assertThat(first.get("msg")).isEqualTo("v1");

        MockConfig updatedConfig =
                new MockConfig(
                        null,
                        List.of(
                                new MockConfig.ResponseBranch(
                                        branchId,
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
                                        MockConfig.BodyMode.SCRIPT,
                                        "return { body: { msg: 'v2' } };",
                                        null,
                null,
                null,
                null)),
                        null,
                        null,
                        null,
                        null,
                        null);
        UpdateMockEndpointRequest update =
                new UpdateMockEndpointRequest(
                        "GET", path, updatedConfig, 5, true, created.endpoint().version());
        adminClient()
                .put()
                .uri("/api/endpoints/" + created.endpoint().id())
                .body(update)
                .retrieve()
                .body(MockEndpointResponse.class);

        Map<String, Object> second =
                mockClient().get().uri(path).retrieve().body(JSON_MAP);
        assertThat(second.get("msg")).isEqualTo("v2");
    }

    @Test
    void runtimeErrorWritesLogWithScriptFailureKind() throws InterruptedException {
        String path = "/script-runtime-" + UUID.randomUUID();
        postEndpointWithBranches("GET", path, List.of(scriptBranch("undefinedVariable();")));

        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(500);
        assertThat(hit.body()).contains("script execution failed");

        Map<String, Object> row = waitForLogRow(path, 8_000);
        assertThat(row.get("dynamicRenderFailed")).isEqualTo(true);
        assertThat(row.get("renderFailureKind")).isEqualTo("script");
        assertThat((String) row.get("renderFailureMessage")).isNotBlank();
    }

    private Map<String, Object> waitForLogRow(String path, long timeoutMs) throws InterruptedException {
        RestClient admin = adminClient();
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            Map<String, Object> page = admin.get().uri("/api/logs?size=50").retrieve().body(JSON_MAP);
            if (page != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> content = (List<Map<String, Object>>) page.get("content");
                if (content != null) {
                    var match =
                            content.stream()
                                    .filter(r -> path.equals(r.get("normalizedPath")))
                                    .findFirst();
                    if (match.isPresent()) {
                        return match.get();
                    }
                }
            }
            Thread.sleep(50);
        }
        throw new AssertionError("No log row for path=" + path + " within " + timeoutMs + "ms");
    }

    private static MockConfig.ResponseBranch scriptBranch(String scriptBody) {
        return new MockConfig.ResponseBranch(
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
                MockConfig.BodyMode.SCRIPT,
                scriptBody,
                null,
                null,
                null,
                null);
    }

    private MockEndpointCreateResponse postEndpointWithBranchesReturning(
            String method, String path, List<MockConfig.ResponseBranch> branches) {
        MockConfig config = new MockConfig(null, branches, null, null, null, null, null);
        CreateMockEndpointRequest request = new CreateMockEndpointRequest(method, path, config, 5, true);
        MockEndpointCreateResponse created =
                adminClient().post().uri("/api/endpoints").body(request).retrieve().body(MockEndpointCreateResponse.class);
        assertThat(created).isNotNull();
        assertThat(created.endpoint()).isNotNull();
        return created;
    }

    private void postEndpointWithBranches(String method, String path, List<MockConfig.ResponseBranch> branches) {
        postEndpointWithBranchesReturning(method, path, branches);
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

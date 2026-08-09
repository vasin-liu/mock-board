package com.mockboard.dispatch;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.MockEndpointResponse;
import com.mockboard.admin.dto.UpdateMockEndpointRequest;
import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.JsonAssertOp;
import com.mockboard.engine.matching.JsonSemanticMode;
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
                        null,
                        "A",
                        null,
                null,
                null,
                null);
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
                        null,
                        "default",
                        null,
                null,
                null,
                null);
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
                        null,
                        "{\"error\":\"not found\"}",
                        null,
                null,
                null,
                null);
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
                        null,
                        "{\"ok\":true}",
                        null,
                null,
                null,
                null);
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
                        null,
                        "ok",
                        null,
                null,
                null,
                null);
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
                        null,
                        "disabled-hit",
                        null,
                null,
                null,
                null);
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
                        null,
                        "default-only",
                        null,
                null,
                null,
                null);
        postEndpointWithBranches("GET", path, List.of(disabledBranch, defaultBranch));

        Hit hit =
                mockClient().get().uri(uri -> uri.path(path).queryParam("a", "1").build())
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("default-only");
    }

    @Test
    void templateQueryParamEcho() {
        String path = "/tpl-echo-" + UUID.randomUUID();
        MockConfig.ResponseBranch branch = templateBranch("{\"id\":\"{{queryParam 'id'}}\"}");
        postEndpointWithBranches("GET", path, List.of(branch));

        Hit hit =
                mockClient().get().uri(uri -> uri.path(path).queryParam("id", "42").build())
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("{\"id\":\"42\"}");
    }

    @Test
    void templateHeaderEcho() {
        String path = "/tpl-header-" + UUID.randomUUID();
        MockConfig.ResponseBranch branch = templateBranch("{\"auth\":\"{{header 'Authorization'}}\"}");
        postEndpointWithBranches("GET", path, List.of(branch));

        Hit hit =
                mockClient()
                        .get()
                        .uri(path)
                        .header("Authorization", "Bearer tok")
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).contains("tok");
    }

    @Test
    void templateBodyJsonPathEcho() {
        String path = "/tpl-body-" + UUID.randomUUID();
        MockConfig.BodyRule bodyRule =
                new MockConfig.BodyRule(BodyMatchType.JSON_PATH, "$.user.id", JsonSemanticMode.EQUAL, null, null, null);
        MockConfig.ResponseBranch branch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        null,
                        true,
                        null,
                        null,
                        bodyRule,
                        200,
                        "application/json",
                        null,
                        MockConfig.BodyMode.TEMPLATE,
                        "{\"userId\":\"{{body '$.user.id'}}\"}",
                        null,
                null,
                null,
                null);
        postEndpointWithBranches("POST", path, List.of(branch));

        Hit hit =
                mockClient()
                        .post()
                        .uri(path)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .body("{\"user\":{\"id\":\"u99\"}}")
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("{\"userId\":\"u99\"}");
    }

    @Test
    void jsonAssertExistsAndEqHitsBranch() {
        String path = "/ja-exists-eq-" + UUID.randomUUID();
        MockConfig.BodyRule assertRule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        null,
                        null,
                        List.of(
                                new MockConfig.BodyAssert("$.user", JsonAssertOp.EXISTS, null),
                                new MockConfig.BodyAssert("$.id", JsonAssertOp.EQ, "\"u1\"")), null, null);
        MockConfig.ResponseBranch matchBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        null,
                        false,
                        null,
                        null,
                        assertRule,
                        200,
                        "text/plain",
                        null,
                        MockConfig.BodyMode.STATIC,
                        "matched-exists-eq",
                        null,
                        null,
                        null,
                        null);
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
                        MockConfig.BodyMode.STATIC,
                        "default",
                        null,
                        null,
                        null,
                        null);
        postEndpointWithBranches("POST", path, List.of(matchBranch, defaultBranch));

        Hit hit =
                mockClient()
                        .post()
                        .uri(path)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .body("{\"user\":{\"name\":\"x\"},\"id\":\"u1\"}")
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("matched-exists-eq");

        Hit missEq =
                mockClient()
                        .post()
                        .uri(path)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .body("{\"user\":{\"name\":\"x\"},\"id\":\"u2\"}")
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(missEq.status().value()).isEqualTo(200);
        assertThat(missEq.body()).isEqualTo("default");
    }

    @Test
    void jsonAssertEmptyHitsBranch() {
        String path = "/ja-empty-" + UUID.randomUUID();
        MockConfig.BodyRule emptyRule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        null,
                        null,
                        List.of(new MockConfig.BodyAssert("$.items", JsonAssertOp.EMPTY, null)), null, null);
        MockConfig.ResponseBranch matchBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        null,
                        false,
                        null,
                        null,
                        emptyRule,
                        200,
                        "text/plain",
                        null,
                        MockConfig.BodyMode.STATIC,
                        "matched-empty",
                        null,
                        null,
                        null,
                        null);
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
                        MockConfig.BodyMode.STATIC,
                        "default",
                        null,
                        null,
                        null,
                        null);
        postEndpointWithBranches("POST", path, List.of(matchBranch, defaultBranch));

        Hit hit =
                mockClient()
                        .post()
                        .uri(path)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .body("{\"items\":[]}")
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("matched-empty");

        Hit miss =
                mockClient()
                        .post()
                        .uri(path)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .body("{\"items\":[1]}")
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(miss.status().value()).isEqualTo(200);
        assertThat(miss.body()).isEqualTo("default");
    }

    @Test
    void jsonAssertGroupsOrHitsBranchWhenSecondGroupMatches() {
        String path = "/ja-groups-or-" + UUID.randomUUID();
        MockConfig.BodyRule assertRule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        null,
                        null,
                        null,
                        List.of(
                                List.of(new MockConfig.BodyAssert("$.a", JsonAssertOp.EQ, "\"miss\"")),
                                List.of(
                                        new MockConfig.BodyAssert("$.b", JsonAssertOp.EXISTS, null),
                                        new MockConfig.BodyAssert("$.c", JsonAssertOp.NOT_EMPTY, null))), null);
        MockConfig.ResponseBranch matchBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        null,
                        false,
                        null,
                        null,
                        assertRule,
                        200,
                        "text/plain",
                        null,
                        MockConfig.BodyMode.STATIC,
                        "matched-groups-or",
                        null,
                        null,
                        null,
                        null);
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
                        MockConfig.BodyMode.STATIC,
                        "default",
                        null,
                        null,
                        null,
                        null);
        postEndpointWithBranches("POST", path, List.of(matchBranch, defaultBranch));

        Hit hit =
                mockClient()
                        .post()
                        .uri(path)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .body("{\"b\":1,\"c\":\"x\"}")
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("matched-groups-or");

        Hit miss =
                mockClient()
                        .post()
                        .uri(path)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .body("{\"a\":\"miss\",\"b\":1}")
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(miss.status().value()).isEqualTo(200);
        assertThat(miss.body()).isEqualTo("default");
    }

    @Test
    void jsonAssertMalformedBodySoftMissNo500() {
        String path = "/ja-soft-" + UUID.randomUUID();
        MockConfig.BodyRule assertRule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        null,
                        null,
                        List.of(new MockConfig.BodyAssert("$.id", JsonAssertOp.EXISTS, null)), null, null);
        MockConfig.ResponseBranch matchBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        null,
                        false,
                        null,
                        null,
                        assertRule,
                        200,
                        "text/plain",
                        null,
                        MockConfig.BodyMode.STATIC,
                        "matched",
                        null,
                        null,
                        null,
                        null);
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
                        MockConfig.BodyMode.STATIC,
                        "default",
                        null,
                        null,
                        null,
                        null);
        postEndpointWithBranches("POST", path, List.of(matchBranch, defaultBranch));

        Hit softMiss =
                mockClient()
                        .post()
                        .uri(path)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .body("not-json{{{")
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(softMiss.status().value()).isNotEqualTo(500);
        assertThat(softMiss.status().value()).isEqualTo(200);
        assertThat(softMiss.body()).isEqualTo("default");
    }

    @Test
    void templateMethodPathEcho() {
        String path = "/tpl-method-" + UUID.randomUUID();
        MockConfig.ResponseBranch branch = templateBranch("{\"m\":\"{{method}}\",\"p\":\"{{path}}\"}");
        postEndpointWithBranches("GET", path, List.of(branch));

        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).contains("\"m\":\"GET\"");
        assertThat(hit.body()).contains("\"p\":\"" + path + "\"");
    }

    @Test
    void staticBodyWithMustacheLiteral() {
        String path = "/tpl-static-" + UUID.randomUUID();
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
                        "application/json",
                        null,
                        MockConfig.BodyMode.STATIC,
                        "{\"x\":\"{{not rendered}}\"}",
                        null,
                null,
                null,
                null);
        postEndpointWithBranches("GET", path, List.of(branch));

        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("{\"x\":\"{{not rendered}}\"}");
    }

    private static MockConfig.ResponseBranch templateBranch(String body) {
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
                MockConfig.BodyMode.TEMPLATE,
                body,
                null,
                null,
                null,
                null);
    }

    @Test
    void templateUrlParamEcho() {
        String path = "/users/{id}";
        MockConfig.ResponseBranch branch =
                templateBranch("{\"userId\":\"{{urlParam 'id'}}\"}");
        postEndpointWithBranches("GET", path, List.of(branch));

        Hit hit =
                mockClient().get().uri("/users/alice")
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("{\"userId\":\"alice\"}");
    }

    @Test
    void templateFakerName() {
        String path = "/tpl-faker-" + UUID.randomUUID();
        MockConfig.ResponseBranch branch = templateBranch("{\"name\":\"{{faker 'name.fullName'}}\"}");
        postEndpointWithBranches("GET", path, List.of(branch));

        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).doesNotContain("{{faker");
        assertThat(hit.body()).contains("\"name\":\"");
    }

    @Test
    void templateTimeHelpers() {
        String path = "/tpl-time-" + UUID.randomUUID();
        MockConfig.ResponseBranch branch =
                templateBranch("{\"ts\":\"{{now}}\",\"day\":\"{{date}}\",\"uid\":\"{{uuid}}\"}");
        postEndpointWithBranches("GET", path, List.of(branch));

        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).contains("\"ts\":\"");
        assertThat(hit.body()).contains("T");
        assertThat(hit.body()).matches(".*\"day\":\"\\d{4}-\\d{2}-\\d{2}\".*");
        assertThat(hit.body())
                .matches("(?i).*\"uid\":\"[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}\".*");
    }

    @Test
    void templateRenderFailure500() {
        String path = "/tpl-fail-" + UUID.randomUUID();
        MockConfig.ResponseBranch branch = templateBranch("{\"x\":\"{{faker 'name.badMethod'}}\"}");
        postEndpointWithBranches("GET", path, List.of(branch));

        Hit hit =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(500);
        assertThat(hit.body()).contains("Template render failed");
    }

    @Test
    void templateLiveReload() {
        String path = "/tpl-reload-" + UUID.randomUUID();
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
                        MockConfig.BodyMode.TEMPLATE,
                        "{\"msg\":\"v1\"}",
                        null,
                null,
                null,
                null);
        MockEndpointCreateResponse created = postEndpointWithBranchesReturning("GET", path, List.of(branch));

        Hit first =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(first.body()).isEqualTo("{\"msg\":\"v1\"}");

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
                                        MockConfig.BodyMode.TEMPLATE,
                                        "{\"msg\":\"v2\"}",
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
                        "GET",
                        path,
                        updatedConfig,
                        5,
                        true,
                        created.endpoint().version());
        adminClient()
                .put()
                .uri("/api/endpoints/" + created.endpoint().id())
                .body(update)
                .retrieve()
                .body(MockEndpointResponse.class);

        Hit second =
                mockClient().get().uri(path)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
        assertThat(second.body()).isEqualTo("{\"msg\":\"v2\"}");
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

    private record HeaderProbe(HttpStatusCode status, HttpHeaders headers) {}

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }
}

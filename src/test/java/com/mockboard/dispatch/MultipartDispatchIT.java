package com.mockboard.dispatch;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.MultipartFieldOp;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * D-18 / MPART-02 / MPART-04 — live mock.port multipart field match + over-cap soft miss.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MultipartDispatchIT {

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
    void multipartFieldsBranchHitOnMockPort() {
        String path = "/mpart-hit-" + UUID.randomUUID();
        MockConfig.BodyRule multipartRule =
                new MockConfig.BodyRule(
                        BodyMatchType.MULTIPART_FIELDS,
                        null,
                        null,
                        null,
                        null,
                        List.of(
                                new MockConfig.MultipartFieldRule("token", MultipartFieldOp.EQUALS, "abc"),
                                new MockConfig.MultipartFieldRule("file", MultipartFieldOp.PRESENT, null)));
        MockConfig.ResponseBranch matchBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        null,
                        false,
                        null,
                        null,
                        multipartRule,
                        200,
                        "text/plain",
                        null,
                        MockConfig.BodyMode.STATIC,
                        "multipart-matched",
                        null,
                        null,
                        null,
                        null);
        MockConfig.ResponseBranch defaultBranch = defaultBranch("multipart-default");
        postEndpointWithBranches("POST", path, List.of(matchBranch, defaultBranch));

        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("token", "abc");
        form.add(
                "file",
                new ByteArrayResource("x".getBytes()) {
                    @Override
                    public String getFilename() {
                        return "a.pdf";
                    }
                });

        Hit hit =
                mockClient()
                        .post()
                        .uri(path)
                        .contentType(MediaType.MULTIPART_FORM_DATA)
                        .body(form)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("multipart-matched");
    }

    @Test
    void multipartFieldsMismatchFallsToDefault() {
        String path = "/mpart-miss-" + UUID.randomUUID();
        MockConfig.BodyRule multipartRule =
                new MockConfig.BodyRule(
                        BodyMatchType.MULTIPART_FIELDS,
                        null,
                        null,
                        null,
                        null,
                        List.of(
                                new MockConfig.MultipartFieldRule("token", MultipartFieldOp.EQUALS, "abc"),
                                new MockConfig.MultipartFieldRule("file", MultipartFieldOp.PRESENT, null)));
        MockConfig.ResponseBranch matchBranch =
                new MockConfig.ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        null,
                        false,
                        null,
                        null,
                        multipartRule,
                        200,
                        "text/plain",
                        null,
                        MockConfig.BodyMode.STATIC,
                        "multipart-matched",
                        null,
                        null,
                        null,
                        null);
        MockConfig.ResponseBranch defaultBranch = defaultBranch("multipart-default");
        postEndpointWithBranches("POST", path, List.of(matchBranch, defaultBranch));

        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("token", "wrong");
        form.add(
                "file",
                new ByteArrayResource("x".getBytes()) {
                    @Override
                    public String getFilename() {
                        return "a.pdf";
                    }
                });

        Hit hit =
                mockClient()
                        .post()
                        .uri(path)
                        .contentType(MediaType.MULTIPART_FORM_DATA)
                        .body(form)
                        .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

        assertThat(hit.status().value()).isEqualTo(200);
        assertThat(hit.body()).isEqualTo("multipart-default");
    }

    private void postEndpointWithBranches(String method, String path, List<MockConfig.ResponseBranch> branches) {
        MockConfig config = new MockConfig(null, branches, null, null, null, null, null);
        CreateMockEndpointRequest request = new CreateMockEndpointRequest(method, path, config, 5, true);
        MockEndpointCreateResponse created =
                adminClient().post().uri("/api/endpoints").body(request).retrieve().body(MockEndpointCreateResponse.class);
        assertThat(created).isNotNull();
        assertThat(created.endpoint()).isNotNull();
    }

    static MockConfig.ResponseBranch defaultBranch(String body) {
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
                "text/plain",
                null,
                MockConfig.BodyMode.STATIC,
                body,
                null,
                null,
                null,
                null);
    }

    private record Hit(HttpStatusCode status, String body) {}

    private static int findFreePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("No free port for mock.port", e);
        }
    }

    /**
     * Cap under test: {@code mock.matching.multipart-max-parts=1} (app soft-miss), while Boot
     * {@code spring.servlet.multipart.max-*} stays at default 1 MiB so the container does not
     * preempt with HTTP 413 (D-05 / Pitfall 3 / T-23-18).
     */
    @Nested
    @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
    class OverCapSoftMiss {

        private static int overCapMockPort;

        @DynamicPropertySource
        static void registerOverCap(DynamicPropertyRegistry registry) {
            overCapMockPort = findFreePort();
            registry.add("mock.port", () -> overCapMockPort);
            registry.add("mock.matching.multipart-max-parts", () -> "1");
        }

        @Value("${local.server.port}")
        int serverPort;

        private RestClient adminClient() {
            return RestClient.create("http://localhost:" + serverPort);
        }

        private RestClient mockClient() {
            return RestClient.create("http://localhost:" + overCapMockPort);
        }

        @Test
        void overCapMultipartSoftMissesWithout500() {
            String path = "/mpart-overcap-" + UUID.randomUUID();
            MockConfig.BodyRule multipartRule =
                    new MockConfig.BodyRule(
                            BodyMatchType.MULTIPART_FIELDS,
                            null,
                            null,
                            null,
                            null,
                            List.of(
                                    new MockConfig.MultipartFieldRule(
                                            "token", MultipartFieldOp.EQUALS, "abc")));
            MockConfig.ResponseBranch matchBranch =
                    new MockConfig.ResponseBranch(
                            UUID.randomUUID().toString(),
                            null,
                            true,
                            null,
                            false,
                            null,
                            null,
                            multipartRule,
                            200,
                            "text/plain",
                            null,
                            MockConfig.BodyMode.STATIC,
                            "multipart-matched",
                            null,
                            null,
                            null,
                            null);
            MockConfig.ResponseBranch defaultBranch = defaultBranch("multipart-default");

            MockConfig config =
                    new MockConfig(null, List.of(matchBranch, defaultBranch), null, null, null, null, null);
            CreateMockEndpointRequest request = new CreateMockEndpointRequest("POST", path, config, 5, true);
            MockEndpointCreateResponse created =
                    adminClient()
                            .post()
                            .uri("/api/endpoints")
                            .body(request)
                            .retrieve()
                            .body(MockEndpointCreateResponse.class);
            assertThat(created).isNotNull();

            // 2 parts > multipart-max-parts=1 → overflow snapshot → MULTIPART_FIELDS soft miss
            MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
            form.add("token", "abc");
            form.add(
                    "file",
                    new ByteArrayResource("x".getBytes()) {
                        @Override
                        public String getFilename() {
                            return "a.pdf";
                        }
                    });

            Hit hit =
                    mockClient()
                            .post()
                            .uri(path)
                            .contentType(MediaType.MULTIPART_FORM_DATA)
                            .body(form)
                            .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));

            assertThat(hit.status().value()).isNotEqualTo(500);
            assertThat(hit.status().value()).isEqualTo(200);
            assertThat(hit.body()).isEqualTo("multipart-default");
            assertThat(hit.body()).isNotEqualTo("multipart-matched");
        }
    }
}

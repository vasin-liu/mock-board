package com.mockboard.logging;

import com.mockboard.domain.RenderFailureKind;
import com.mockboard.domain.RequestLog;
import com.mockboard.repository.RequestLogRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * D-17/D-18 — dynamic render failure kind and message persist through writer and admin API.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RequestLogIT {

    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP =
            new ParameterizedTypeReference<>() {};

    @DynamicPropertySource
    static void h2Flyway(DynamicPropertyRegistry registry) {
        registry.add(
                "spring.datasource.url",
                () -> "jdbc:h2:mem:dyn-render-"
                        + UUID.randomUUID()
                        + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON");
        registry.add("spring.flyway.placeholders.jsonFormat", () -> "FORMAT JSON");
        registry.add("mock.logs.flush-interval-ms", () -> 50);
        registry.add("mock.logs.batch-size", () -> 1);
    }

    @Autowired
    RequestLogWriter requestLogWriter;

    @Autowired
    RequestLogRepository requestLogRepository;

    @LocalServerPort
    int serverPort;

    @Test
    void scriptFailureKindPersistsViaWriter() throws InterruptedException {
        String path = "/script-fail-" + UUID.randomUUID();
        String message = "ReferenceError: foo is not defined";

        assertThat(requestLogWriter.enqueue(
                new CallLogEvent(
                        Instant.now(),
                        "GET",
                        path,
                        500,
                        LogOutcome.MATCHED,
                        12L,
                        "127.0.0.1",
                        UUID.randomUUID(),
                        "branch-script",
                        1L,
                        0,
                        false,
                        "application/json",
                        0,
                        null,
                        false,
                        true,
                        RenderFailureKind.SCRIPT,
                        message,
                        "script failed",
                        null,
                        null))).isTrue();

        RequestLog saved = waitForPersisted(path, 8_000);
        assertThat(saved.isDynamicRenderFailed()).isTrue();
        assertThat(saved.getRenderFailureKind()).isEqualTo(RenderFailureKind.SCRIPT);
        assertThat(saved.getRenderFailureMessage()).isEqualTo(message);
    }

    @Test
    void templateFailureKindPersistsViaWriter() throws InterruptedException {
        String path = "/template-fail-" + UUID.randomUUID();

        assertThat(requestLogWriter.enqueue(
                new CallLogEvent(
                        Instant.now(),
                        "POST",
                        path,
                        500,
                        LogOutcome.MATCHED,
                        8L,
                        "10.0.0.1",
                        UUID.randomUUID(),
                        "branch-template",
                        2L,
                        10,
                        false,
                        "application/json",
                        0,
                        null,
                        false,
                        true,
                        RenderFailureKind.TEMPLATE,
                        "missing helper",
                        "template failed",
                        null,
                        null))).isTrue();

        RequestLog saved = waitForPersisted(path, 8_000);
        assertThat(saved.isDynamicRenderFailed()).isTrue();
        assertThat(saved.getRenderFailureKind()).isEqualTo(RenderFailureKind.TEMPLATE);
        assertThat(saved.getRenderFailureMessage()).isEqualTo("missing helper");
    }

    @Test
    void longFailureMessageTruncatedTo1024() throws InterruptedException {
        String path = "/long-msg-" + UUID.randomUUID();
        String longMessage = "x".repeat(2000);

        assertThat(requestLogWriter.enqueue(
                new CallLogEvent(
                        Instant.now(),
                        "GET",
                        path,
                        500,
                        LogOutcome.MATCHED,
                        3L,
                        null,
                        null,
                        null,
                        null,
                        null,
                        false,
                        null,
                        0,
                        null,
                        false,
                        true,
                        RenderFailureKind.SCRIPT,
                        longMessage,
                        null,
                        null,
                        null))).isTrue();

        RequestLog saved = waitForPersisted(path, 8_000);
        assertThat(saved.getRenderFailureMessage()).hasSize(1024);
        assertThat(saved.getRenderFailureMessage()).isEqualTo(longMessage.substring(0, 1024));
    }

    @Test
    void scriptFailureExposedInAdminApi() throws InterruptedException {
        String path = "/api-script-fail-" + UUID.randomUUID();
        String message = "TypeError: cannot read property";

        assertThat(requestLogWriter.enqueue(
                new CallLogEvent(
                        Instant.now(),
                        "GET",
                        path,
                        500,
                        LogOutcome.MATCHED,
                        5L,
                        "127.0.0.1",
                        UUID.randomUUID(),
                        "b1",
                        1L,
                        0,
                        false,
                        "application/json",
                        0,
                        null,
                        false,
                        true,
                        RenderFailureKind.SCRIPT,
                        message,
                        "summary",
                        null,
                        null))).isTrue();

        waitForPersisted(path, 8_000);

        RestClient admin = RestClient.create("http://localhost:" + serverPort);
        Map<String, Object> page = admin.get().uri("/api/logs?size=50").retrieve().body(JSON_MAP);
        assertThat(page).isNotNull();

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> content = (List<Map<String, Object>>) page.get("content");
        Map<String, Object> row =
                content.stream().filter(r -> path.equals(r.get("normalizedPath"))).findFirst().orElseThrow();

        assertThat(row.get("dynamicRenderFailed")).isEqualTo(true);
        assertThat(row.get("renderFailureKind")).isEqualTo("script");
        assertThat(row.get("renderFailureMessage")).isEqualTo(message);
    }

    private RequestLog waitForPersisted(String path, long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            List<RequestLog> rows = requestLogRepository.findAll().stream()
                    .filter(log -> path.equals(log.getNormalizedPath()))
                    .toList();
            if (!rows.isEmpty()) {
                return rows.getFirst();
            }
            Thread.sleep(50);
        }
        throw new AssertionError("No persisted log for path=" + path + " within " + timeoutMs + "ms");
    }
}

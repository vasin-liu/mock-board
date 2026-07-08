package com.mockboard.engine.script;

import com.mockboard.engine.matching.MatchRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScriptRenderServiceTest {

    private ScriptRenderService service;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        service =
                new ScriptRenderService(
                        new GraalJsContextFactory(),
                        new ScriptStaticScanner(),
                        objectMapper,
                        1000,
                        2,
                        1024);
    }

    @Test
    void validateCompile_throwsOnSyntaxError() {
        UUID branchId = UUID.randomUUID();
        assertThatThrownBy(() -> service.validateCompile(branchId.toString(), "return {"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("branchId=" + branchId);
    }

    @Test
    void validateCompile_runsScannerAndParse() {
        UUID branchId = UUID.randomUUID();
        assertThatThrownBy(() -> service.validateCompile(branchId.toString(), "Java.type('java.lang.Runtime');"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("branchId=" + branchId)
                .hasMessageContaining("Forbidden construct");
    }

    @Test
    void execute_happyPathReturnsScriptResultWithinTimeout() {
        ScriptResult result =
                service.execute(
                        UUID.randomUUID(),
                        1L,
                        "branch-a",
                        "return { status: 201, body: 'ok' };",
                        MatchRequest.ofPathOnly("GET", "/x"),
                        null,
                        false,
                        new ScriptResultMapper.BranchDefaults("application/json", 200));

        assertThat(result.status()).hasValue(201);
        assertThat(new String(result.bodyBytes(), StandardCharsets.UTF_8)).isEqualTo("ok");
    }

    @Test
    void execute_timeoutThrowsScriptRenderException() {
        ScriptRenderService slowService =
                new ScriptRenderService(
                        new GraalJsContextFactory(),
                        new ScriptStaticScanner(),
                        objectMapper,
                        50,
                        4,
                        1024);
        try {
            assertThatThrownBy(
                            () ->
                                    slowService.execute(
                                            UUID.randomUUID(),
                                            1L,
                                            "branch-a",
                                            "while (true) {}",
                                            MatchRequest.ofPathOnly("GET", "/x"),
                                            null,
                                            false,
                                            new ScriptResultMapper.BranchDefaults("application/json", 200)))
                    .isInstanceOf(ScriptRenderException.class)
                    .hasMessageContaining("timeout");
        } finally {
            slowService.shutdownExecutor();
        }
    }

    @Test
    void execute_outputOverMaxBytesFails() {
        ScriptRenderService cappedService =
                new ScriptRenderService(
                        new GraalJsContextFactory(),
                        new ScriptStaticScanner(),
                        objectMapper,
                        5000,
                        2,
                        8);
        try {
            assertThatThrownBy(
                            () ->
                                    cappedService.execute(
                                            UUID.randomUUID(),
                                            1L,
                                            "branch-a",
                                            "return '0123456789';",
                                            MatchRequest.ofPathOnly("GET", "/x"),
                                            null,
                                            false,
                                            new ScriptResultMapper.BranchDefaults("application/json", 200)))
                    .isInstanceOf(ScriptRenderException.class)
                    .hasMessageContaining("output exceeds max size");
        } finally {
            cappedService.shutdownExecutor();
        }
    }

    @Test
    void invalidateForEndpoints_removesCacheEntriesByEndpointPrefix() {
        UUID endpointId = UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        MatchRequest request = MatchRequest.ofPathOnly("GET", "/x");

        service.execute(
                endpointId,
                1L,
                branchId,
                "return 'v1';",
                request,
                null,
                false,
                new ScriptResultMapper.BranchDefaults("application/json", 200));
        service.invalidateForEndpoints(List.of(endpointId));

        ScriptResult afterInvalidate =
                service.execute(
                        endpointId,
                        2L,
                        branchId,
                        "return 'v2';",
                        request,
                        null,
                        false,
                        new ScriptResultMapper.BranchDefaults("application/json", 200));
        assertThat(new String(afterInvalidate.bodyBytes(), StandardCharsets.UTF_8)).isEqualTo("v2");
    }

    @Test
    void sequentialExecutes_doNotShareGuestState() {
        UUID endpointId = UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        MatchRequest request = MatchRequest.ofPathOnly("GET", "/x");
        String script =
                "globalThis.__counter = (globalThis.__counter || 0) + 1; return String(__counter);";

        ScriptResult first =
                service.execute(
                        endpointId,
                        1L,
                        branchId,
                        script,
                        request,
                        null,
                        false,
                        new ScriptResultMapper.BranchDefaults("application/json", 200));
        ScriptResult second =
                service.execute(
                        endpointId,
                        1L,
                        branchId,
                        script,
                        request,
                        null,
                        false,
                        new ScriptResultMapper.BranchDefaults("application/json", 200));

        assertThat(new String(first.bodyBytes(), StandardCharsets.UTF_8)).isEqualTo("1");
        assertThat(new String(second.bodyBytes(), StandardCharsets.UTF_8)).isEqualTo("1");
    }

    @Test
    void scriptExecutorThreadNamesUseDedicatedPrefix() throws Exception {
        assertThat(service.executorThreadNameForTest()).startsWith("script-executor");
    }
}

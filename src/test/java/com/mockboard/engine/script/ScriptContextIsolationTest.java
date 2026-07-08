package com.mockboard.engine.script;

import com.mockboard.engine.matching.MatchRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * D-36 — per-request Graal {@code Context} instances do not leak guest state across executions.
 */
class ScriptContextIsolationTest {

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
                        5000,
                        2,
                        1024);
        warmUpGraal();
    }

    private void warmUpGraal() {
        service.execute(
                UUID.randomUUID(),
                1L,
                "warmup",
                "return 1;",
                MatchRequest.ofPathOnly("GET", "/warmup"),
                null,
                false,
                new ScriptResultMapper.BranchDefaults("application/json", 200));
    }

    @Test
    void sequentialExecutions_doNotShareGlobalState() {
        UUID endpointId = UUID.randomUUID();
        String branchId = UUID.randomUUID().toString();
        MatchRequest request = MatchRequest.ofPathOnly("GET", "/x");

        service.execute(
                endpointId,
                1L,
                branchId,
                "globalThis.counter = 42; return 'first';",
                request,
                null,
                false,
                new ScriptResultMapper.BranchDefaults("application/json", 200));

        ScriptResult second =
                service.execute(
                        endpointId,
                        1L,
                        branchId,
                        """
                if (globalThis.counter !== undefined) {
                  return 'leaked:' + globalThis.counter;
                }
                return 'isolated';
                """,
                        request,
                        null,
                        false,
                        new ScriptResultMapper.BranchDefaults("application/json", 200));

        assertThat(new String(second.bodyBytes(), StandardCharsets.UTF_8)).isEqualTo("isolated");
    }
}

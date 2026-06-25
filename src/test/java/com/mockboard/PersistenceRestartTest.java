package com.mockboard;

import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.repository.MockEndpointRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves DATA-01 "survives restart" against a FILE-mode H2 database (Pitfall 1: an in-memory URL
 * would pass falsely). Boots two independent Spring contexts pointing at the same temp file DB:
 * the first writes an endpoint and closes; the second — a fresh process-equivalent context — reads
 * the same row back and asserts the JSON config round-trips intact.
 */
class PersistenceRestartTest {

    @TempDir
    static Path tempDir;

    @Test
    void writtenDataIsReadableAfterRestart() {
        String dbFile = tempDir.resolve("restart-db").toString().replace('\\', '/');
        String url = "jdbc:h2:file:" + dbFile
                + ";MODE=PostgreSQL;DB_CLOSE_ON_EXIT=FALSE;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON";

        UUID id;
        MockConfig config = new MockConfig("survives restart");

        // First context: write then shut down (releases the H2 file).
        try (ConfigurableApplicationContext first = bootContext(url)) {
            MockEndpoint endpoint = new MockEndpoint();
            endpoint.setMethod("PUT");
            endpoint.setPath("/restart-" + UUID.randomUUID());
            endpoint.setConfig(config);
            endpoint.setUpdatedBy("test");
            id = first.getBean(MockEndpointRepository.class).save(endpoint).getId();
        }

        // Second context against the SAME file DB: the row must still be there.
        try (ConfigurableApplicationContext second = bootContext(url)) {
            MockEndpoint reloaded = second.getBean(MockEndpointRepository.class)
                    .findById(id)
                    .orElseThrow();
            MockConfig reloadedConfig = reloaded.getConfig();
            assertThat(reloadedConfig.description()).isEqualTo(config.description());
            assertThat(reloadedConfig.responses()).isNotNull().isNotEmpty();
        }
    }

    private static ConfigurableApplicationContext bootContext(String url) {
        // Pass as command-line args, not .properties(): builder default properties rank BELOW
        // application.yml, so a defaults-level override would be silently ignored and the test
        // would run against the shared ./data DB. Command-line args outrank config data.
        return new SpringApplicationBuilder(MockBoardApplication.class)
                .web(WebApplicationType.NONE)
                .run(
                        "--spring.datasource.url=" + url,
                        "--server.port=0",
                        "--mock.port=0");
    }
}

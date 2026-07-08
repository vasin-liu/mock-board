package com.mockboard;

import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.repository.MockEndpointRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * D-05 / D-08: the same Flyway V1–V4 script set runs on real PostgreSQL (not just H2
 * MODE=PostgreSQL approximation) and {@code jsonb} JSON round-trips match H2 behavior (Pitfall 4).
 * Class name {@code *IT} routes through Failsafe ({@code mvn verify}), not Surefire.
 */
@SpringBootTest
@Testcontainers
class MigrationPostgresIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    /**
     * PostgreSQL parses JSON literals into jsonb natively and rejects H2's {@code FORMAT JSON}
     * value-expression — override the Flyway placeholder to empty (see 01-02 SUMMARY deviation).
     */
    @DynamicPropertySource
    static void pgFlywayPlaceholders(DynamicPropertyRegistry registry) {
        registry.add("spring.flyway.placeholders.jsonFormat", () -> "");
    }

    @Autowired
    MockEndpointRepository repository;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void flywayAppliesV1ThroughV4OnRealPostgres() {
        assertThat(tableExists("mock_endpoint")).isTrue();
        assertThat(tableExists("global_settings")).isTrue();
        assertThat(tableExists("request_log")).isTrue();
        assertThat(indexExists("idx_request_log_timestamp")).isTrue();
        assertThat(indexExists("idx_mock_endpoint_method_path")).isFalse();
        assertThat(columnExists("request_log", "dynamic_render_failed")).isTrue();
        assertThat(columnExists("request_log", "render_failure_kind")).isTrue();
        assertThat(columnExists("request_log", "render_failure_message")).isTrue();
        assertThat(columnExists("request_log", "template_render_failed")).isFalse();

        assertThat(repository.count()).isGreaterThanOrEqualTo(1);
        assertThat(repository.findByMethodAndPath("GET", "/hello")).isPresent();

        MockEndpoint endpoint = new MockEndpoint();
        endpoint.setMethod("POST");
        endpoint.setPath("/pg-round-trip-" + UUID.randomUUID());
        endpoint.setConfig(new MockConfig("postgres json round trip"));
        endpoint.setUpdatedBy("it");

        MockEndpoint saved = repository.save(endpoint);
        repository.flush();

        MockEndpoint reloaded = repository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getConfig()).isEqualTo(new MockConfig("postgres json round trip"));
    }

    private boolean tableExists(String name) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_name = ?",
                Integer.class,
                name);
        return count != null && count > 0;
    }

    private boolean indexExists(String name) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM pg_indexes WHERE indexname = ?",
                Integer.class,
                name);
        return count != null && count > 0;
    }

    private boolean columnExists(String tableName, String columnName) {
        Integer count = jdbc.queryForObject(
                """
                SELECT COUNT(*) FROM information_schema.columns
                 WHERE table_name = ? AND column_name = ?
                """,
                Integer.class,
                tableName,
                columnName);
        return count != null && count > 0;
    }
}

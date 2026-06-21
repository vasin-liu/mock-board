package com.mockboard;

import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.repository.MockEndpointRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * D-05 / success criterion 3: the SAME Flyway V1 script runs on real PostgreSQL (not just H2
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

    @Test
    void flywayMigratesAndJsonRoundTripsOnRealPostgres() {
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
}

package com.mockboard.repository;

import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * DATA-01 / DATA-02: persists the {@link MockEndpoint} aggregate through the JPA repository against
 * the configured H2 file database (MODE=PostgreSQL) and asserts JSON column round-trip fidelity,
 * Flyway seed visibility, and auto-populated audit fields.
 */
@SpringBootTest
class MockEndpointRepositoryH2Test {

    @Autowired
    MockEndpointRepository repository;

    @Test
    void flywaySeedIsReadable() {
        assertThat(repository.count()).isGreaterThanOrEqualTo(1);
        assertThat(repository.findByMethodAndPath("GET", "/hello")).isPresent();
    }

    @Test
    void jsonConfigRoundTripsWithoutDoubleEscaping() {
        MockEndpoint endpoint = new MockEndpoint();
        endpoint.setMethod("POST");
        endpoint.setPath("/round-trip-" + UUID.randomUUID());
        endpoint.setConfig(new MockConfig("round trip config"));
        endpoint.setUpdatedBy("test");

        MockEndpoint saved = repository.save(endpoint);
        repository.flush();

        MockEndpoint reloaded = repository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getConfig()).isEqualTo(new MockConfig("round trip config"));
    }

    @Test
    void auditFieldsArePopulatedOnSave() {
        MockEndpoint endpoint = new MockEndpoint();
        endpoint.setMethod("GET");
        endpoint.setPath("/audit-check-" + UUID.randomUUID());
        endpoint.setConfig(new MockConfig("audit"));
        endpoint.setUpdatedBy("test");

        MockEndpoint saved = repository.save(endpoint);

        assertThat(saved.getVersion()).isGreaterThanOrEqualTo(0);
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
    }
}

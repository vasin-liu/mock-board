package com.mockboard.admin;

import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.engine.matching.QueryMatchType;
import com.mockboard.repository.MockEndpointRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EndpointMigrationIT {

    @Autowired
    private MockEndpointRepository repository;

    @Autowired
    private EndpointMigrationRunner migrationRunner;

    @BeforeEach
    void cleanLegacyFixtures() {
        repository.findAllByMethodAndPath("GET", "/merge-test").forEach(repository::delete);
        repository.findAllByMethodAndPath("GET", "/wrap-legacy").forEach(repository::delete);
    }

    @Test
    void mergesDuplicateMethodPathRows() {
        MockEndpoint first = legacyEndpoint("GET", "/merge-test", 3, "{\"a\":1}", List.of(
                new MockConfig.QueryRule("q", QueryMatchType.EXACT, "1")));
        MockEndpoint second = legacyEndpoint("GET", "/merge-test", 7, "{\"b\":2}", List.of(
                new MockConfig.QueryRule("q", QueryMatchType.EXACT, "1"),
                new MockConfig.QueryRule("x", QueryMatchType.EXACT, "2")));
        repository.save(first);
        repository.save(second);

        migrationRunner.migrateLegacyRows();

        List<MockEndpoint> survivors = repository.findAllByMethodAndPath("GET", "/merge-test");
        assertThat(survivors).hasSize(1);

        MockEndpoint survivor = survivors.getFirst();
        assertThat(survivor.getPriority()).isEqualTo(3);
        assertThat(survivor.getConfig().responses()).hasSize(2);
        assertThat(survivor.getConfig().responses().stream().filter(MockConfig.ResponseBranch::isDefault))
                .hasSize(1);

        MockConfig.ResponseBranch defaultBranch =
                survivor.getConfig().responses().stream()
                        .filter(MockConfig.ResponseBranch::isDefault)
                        .findFirst()
                        .orElseThrow();
        assertThat(defaultBranch.body()).isEqualTo("{\"a\":1}");
        assertThat(survivor.getConfig().body()).isNull();
    }

    @Test
    void wrapsSingleLegacyRow() {
        MockEndpoint row =
                legacyEndpoint(
                        "GET",
                        "/wrap-legacy",
                        5,
                        "{\"legacy\":true}",
                        List.of());
        repository.save(row);

        migrationRunner.migrateLegacyRows();

        MockEndpoint migrated = repository.findById(row.getId()).orElseThrow();
        assertThat(migrated.getConfig().responses()).hasSize(1);
        MockConfig.ResponseBranch branch = migrated.getConfig().responses().getFirst();
        assertThat(branch.isDefault()).isTrue();
        assertThat(branch.body()).isEqualTo("{\"legacy\":true}");
        assertThat(migrated.getConfig().body()).isNull();
    }

    @Test
    void migrationIsIdempotent() {
        MockEndpoint row =
                legacyEndpoint(
                        "GET",
                        "/wrap-legacy",
                        5,
                        "{\"legacy\":true}",
                        List.of());
        repository.save(row);

        migrationRunner.migrateLegacyRows();
        int branchesAfterFirst = repository.findById(row.getId()).orElseThrow().getConfig().responses().size();

        migrationRunner.migrateLegacyRows();
        int branchesAfterSecond = repository.findById(row.getId()).orElseThrow().getConfig().responses().size();

        assertThat(branchesAfterSecond).isEqualTo(branchesAfterFirst);
    }

    private static MockEndpoint legacyEndpoint(
            String method, String path, int priority, String body, List<MockConfig.QueryRule> queryRules) {
        MockEndpoint endpoint = new MockEndpoint();
        endpoint.setMethod(method);
        endpoint.setPath(path);
        endpoint.setPriority(priority);
        endpoint.setEnabled(true);
        endpoint.setConfig(
                new MockConfig("legacy", null, body, "application/json", queryRules, null, null));
        endpoint.setUpdatedBy("test");
        return endpoint;
    }
}

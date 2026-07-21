package com.mockboard.admin;

import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.engine.routing.PathNormalizer;
import com.mockboard.repository.MockEndpointRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Normalizes legacy Phase 3 {@link MockConfig} rows into {@code responses[]} branches at startup
 * (D-11). Invoked synchronously from {@link com.mockboard.engine.routing.RouteRegistry#rebuild()}
 * before the routing snapshot is built so dispatch never sees unmigrated rows.
 */
@Component
public class EndpointMigrationRunner {

    private static final Logger log = LoggerFactory.getLogger(EndpointMigrationRunner.class);

    private final MockEndpointRepository repository;

    public EndpointMigrationRunner(MockEndpointRepository repository) {
        this.repository = repository;
    }

    /**
     * Idempotent: rows that already have a non-empty {@code responses[]} are left unchanged.
     * Duplicate {@code method+path} rows are merged into one endpoint with multiple branches.
     */
    public void migrateLegacyRows() {
        List<MockEndpoint> all = repository.findAll();
        Map<String, List<MockEndpoint>> groups = new LinkedHashMap<>();
        int skipped = 0;

        for (MockEndpoint endpoint : all) {
            MockConfig config = endpoint.getConfig() != null ? endpoint.getConfig() : new MockConfig(null);
            if (config.responses() != null && !config.responses().isEmpty()) {
                skipped++;
                continue;
            }
            String key = endpoint.getMethod() + "\0" + PathNormalizer.normalize(endpoint.getPath());
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(endpoint);
        }

        if (groups.isEmpty()) {
            if (skipped > 0) {
                log.debug("Migration skipped — all {} endpoints already have responses[]", skipped);
            }
            return;
        }

        int mergedRows = 0;
        int branchesCreated = 0;
        int groupsMigrated = 0;

        for (List<MockEndpoint> group : groups.values()) {
            groupsMigrated++;
            mergedRows += group.size() - 1;

            List<MockConfig.ResponseBranch> branches = new ArrayList<>();
            for (MockEndpoint row : group) {
                branches.add(legacyToBranch(row));
            }

            int minConditions = Integer.MAX_VALUE;
            int defaultIndex = 0;
            for (int i = 0; i < branches.size(); i++) {
                int count = branchConditionCount(branches.get(i));
                if (count < minConditions) {
                    minConditions = count;
                    defaultIndex = i;
                }
            }
            branches = markDefaultBranch(branches, defaultIndex);

            MockEndpoint survivor =
                    group.stream()
                            .min(
                                    Comparator.comparingInt(MockEndpoint::getPriority)
                                            .thenComparing(MockEndpoint::getCreatedAt))
                            .orElseThrow();

            int minPriority = group.stream().mapToInt(MockEndpoint::getPriority).min().orElse(survivor.getPriority());
            String endpointDescription =
                    group.stream()
                            .map(e -> e.getConfig() != null ? e.getConfig().description() : null)
                            .filter(Objects::nonNull)
                            .filter(s -> !s.isBlank())
                            .max(Comparator.comparingInt(String::length))
                            .orElse(survivor.getConfig() != null ? survivor.getConfig().description() : null);

            survivor.setPriority(minPriority);
            survivor.setConfig(
                    new MockConfig(endpointDescription, branches, null, null, null, null, null));

            repository.save(survivor);
            for (MockEndpoint row : group) {
                if (!row.getId().equals(survivor.getId())) {
                    repository.delete(row);
                }
            }

            branchesCreated += branches.size();
        }

        log.info(
                "Migrated {} groups, merged {} rows into {} endpoints, created {} branches",
                groupsMigrated,
                mergedRows,
                groupsMigrated,
                branchesCreated);
    }

    private static MockConfig.ResponseBranch legacyToBranch(MockEndpoint row) {
        MockConfig cfg = row.getConfig() != null ? row.getConfig() : new MockConfig(null);
        return new MockConfig.ResponseBranch(
                row.getId().toString(),
                null,
                true,
                cfg.description(),
                false,
                cfg.queryRules(),
                cfg.headerRules(),
                cfg.bodyRule(),
                null,
                cfg.contentType(),
                null,
                null,
                cfg.body(),
                null,
                null,
                null,
                null);
    }

    private static List<MockConfig.ResponseBranch> markDefaultBranch(
            List<MockConfig.ResponseBranch> branches, int defaultIndex) {
        List<MockConfig.ResponseBranch> updated = new ArrayList<>(branches.size());
        for (int i = 0; i < branches.size(); i++) {
            MockConfig.ResponseBranch branch = branches.get(i);
            updated.add(
                    new MockConfig.ResponseBranch(
                            branch.id(),
                            branch.name(),
                            branch.enabled(),
                            branch.description(),
                            i == defaultIndex,
                            branch.queryRules(),
                            branch.headerRules(),
                            branch.bodyRule(),
                            branch.statusCode(),
                            branch.contentType(),
                            branch.headers(),
                            branch.bodyMode(),
                            branch.body(),
                            branch.delayMs(),
                            branch.faultMode(),
                            branch.timeoutStyle(),
                            branch.malformedPreset()));
        }
        return updated;
    }

    private static int branchConditionCount(MockConfig.ResponseBranch branch) {
        int count = 0;
        if (branch.queryRules() != null) {
            count += branch.queryRules().size();
        }
        if (branch.headerRules() != null) {
            count += branch.headerRules().size();
        }
        if (branch.bodyRule() != null) {
            count += 1;
        }
        return count;
    }
}

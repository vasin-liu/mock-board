package com.mockboard.admin;

import com.mockboard.domain.RequestLog;
import jakarta.persistence.Column;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phase 25 regression freeze (LOGN-02 / D-04 / D-06 / LOGN-F01):
 * diagnose-from-log must never persist near-miss / runner-up columns and must never enter the mock hot path.
 *
 * <p>Surefire gate (plan 25-05 Task 2): {@code
 * BranchSelectorTest,TryMatchServiceTest,NearMissDiagnosticsTest,RequestLogNearMissServiceTest,RequestLogNearMissNoPersistTest,SnapshotBodyReconstructorTest
 * }
 */
class RequestLogNearMissNoPersistTest {

    private static final Pattern FORBIDDEN_FIELD =
            Pattern.compile("near[_]?miss|runner[_]?up", Pattern.CASE_INSENSITIVE);

    private static final Pattern NEAR_MISS_COLUMN =
            Pattern.compile("\\bnear_miss\\b", Pattern.CASE_INSENSITIVE);

    @Test
    void requestLogEntityHasNoNearMissOrRunnerUpFields() throws IOException {
        for (Field field : RequestLog.class.getDeclaredFields()) {
            assertThat(FORBIDDEN_FIELD.matcher(field.getName()).find())
                    .as("RequestLog field %s must not be near-miss / runner-up", field.getName())
                    .isFalse();
            Column column = field.getAnnotation(Column.class);
            if (column != null && !column.name().isBlank()) {
                assertThat(FORBIDDEN_FIELD.matcher(column.name()).find())
                        .as("RequestLog @Column name on %s", field.getName())
                        .isFalse();
            }
        }

        String source = Files.readString(projectSource("src/main/java/com/mockboard/domain/RequestLog.java"));
        assertThat(source.toLowerCase(Locale.ROOT))
                .as("RequestLog.java source must not introduce near-miss / runner-up identifiers")
                .doesNotContain("nearmiss")
                .doesNotContain("near_miss")
                .doesNotContain("runnerup")
                .doesNotContain("runner_up");
    }

    @Test
    void flywayMigrationsDoNotAddNearMissColumns() throws IOException {
        Path migrationDir = projectSource("src/main/resources/db/migration");
        assertThat(migrationDir).isDirectory();

        List<Path> sqlFiles;
        try (Stream<Path> stream = Files.list(migrationDir)) {
            sqlFiles = stream
                    .filter(p -> p.getFileName().toString().matches("V\\d+__.*\\.sql"))
                    .sorted()
                    .toList();
        }
        assertThat(sqlFiles).as("expected Flyway V*__*.sql under db/migration").isNotEmpty();

        for (Path sql : sqlFiles) {
            String text = Files.readString(sql, StandardCharsets.UTF_8);
            assertThat(NEAR_MISS_COLUMN.matcher(text).find())
                    .as("%s must not add near_miss columns (LOGN-F01 / D-04)", sql.getFileName())
                    .isFalse();
            assertThat(text.toLowerCase(Locale.ROOT))
                    .as("%s must not introduce runner_up columns", sql.getFileName())
                    .doesNotContain("runner_up");
        }
    }

    @Test
    void mockDispatchFilterDoesNotImportNearMissDiagnostics() throws IOException {
        String source =
                Files.readString(projectSource("src/main/java/com/mockboard/dispatch/MockDispatchFilter.java"));
        assertThat(source)
                .as("MockDispatchFilter must not reference NearMissDiagnostics (D-06 hot-path freeze)")
                .doesNotContain("NearMissDiagnostics");
    }

    private static Path projectSource(String relative) {
        Path fromUserDir = Path.of(System.getProperty("user.dir"), relative);
        if (Files.exists(fromUserDir)) {
            return fromUserDir;
        }
        // Surefire may run with cwd = module root or a nested target dir; walk up a few levels.
        Path cwd = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int i = 0; i < 4; i++) {
            Path candidate = cwd.resolve(relative);
            if (Files.exists(candidate)) {
                return candidate;
            }
            cwd = cwd.getParent();
            if (cwd == null) {
                break;
            }
        }
        throw new IllegalStateException("Cannot resolve project file: " + relative);
    }
}

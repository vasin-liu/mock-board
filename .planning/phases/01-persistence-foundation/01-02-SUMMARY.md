---
phase: 01-persistence-foundation
plan: 02
subsystem: persistence
tags: [jpa, hibernate, jsonb, flyway, h2, postgresql, rest-api, auditing, optimistic-lock, tdd]

requires:
  - Maven scaffold + application.yml + JDK 21 build (01-01)
provides:
  - MockEndpoint aggregate root (stable top-level columns + jsonb document column + audit/optimistic-lock)
  - MockConfig record (evolvable JSON document payload)
  - MockEndpointRepository storage seam (Spring Data JPA; findByMethodAndPath/findByEnabledTrue)
  - Flyway V1 migration (portable mock_endpoint table + indexes + GET /hello seed)
  - Admin API /api/endpoints (GET list, GET /{id}, POST create) + Create/Response DTOs
  - Cross-engine JSON-seed pattern via Flyway placeholder ${jsonFormat}
affects: [01-03, 01-04, 01-05, 01-06]

tech-stack:
  added: [spring-boot-flyway autoconfig module]
  patterns: [JSON document column via @JdbcTypeCode(SqlTypes.JSON) to a record, storage seam over JpaRepository, Flyway-owned schema with ddl-auto=validate, Flyway placeholder for dialect-specific JSON literal, RANDOM_PORT + RestClient web tests]

key-files:
  created:
    - src/main/java/com/mockboard/domain/MockEndpoint.java
    - src/main/java/com/mockboard/domain/MockConfig.java
    - src/main/java/com/mockboard/repository/MockEndpointRepository.java
    - src/main/java/com/mockboard/admin/MockEndpointController.java
    - src/main/java/com/mockboard/admin/dto/CreateMockEndpointRequest.java
    - src/main/java/com/mockboard/admin/dto/MockEndpointResponse.java
    - src/main/resources/db/migration/V1__init.sql
    - src/test/java/com/mockboard/repository/MockEndpointRepositoryH2Test.java
    - src/test/java/com/mockboard/admin/MockEndpointApiTest.java
    - src/test/java/com/mockboard/PersistenceRestartTest.java
  modified:
    - pom.xml
    - src/main/resources/application.yml

key-decisions:
  - "Boot 4 modularized autoconfig: flyway-core alone does NOT auto-run migrations; depend on org.springframework.boot:spring-boot-flyway"
  - "No single JSON literal parses identically on H2 + PostgreSQL; use a Flyway placeholder (FORMAT JSON on H2, empty on PG) to keep one migration script"
  - "Web tests use RANDOM_PORT + RestClient (Boot 4 relocated MockMvc and TestRestTemplate autoconfig)"
  - "Created paths in tests carry a UUID suffix because the H2 file DB persists and (method, path) is unique"

patterns-established:
  - "JSON document column: map a structured record via @JdbcTypeCode(SqlTypes.JSON), never a raw String (Pitfall 4)"
  - "Cross-engine Flyway literal differences resolved with placeholders, not forked scripts"
  - "Restart-persistence proven by booting two contexts against the same @TempDir file DB"

requirements-completed: [DATA-01, DATA-02]

duration: 60min
completed: 2026-06-21
---

# Phase 1 Plan 02: MockEndpoint Aggregate + Flyway V1 + /api/endpoints Summary

**Persistence vertical slice: a `MockEndpoint` aggregate with a `jsonb` document column persisted through a Spring Data JPA storage seam to file-mode H2, a single portable Flyway V1 migration (table + seed), and a `/api/endpoints` read/write API — with restart-persistence proven against a real file DB.**

## Performance
- **Duration:** ~60 min
- **Completed:** 2026-06-21
- **Tasks:** 3 (Tasks 1 & 2 TDD: RED → GREEN; Task 3 auto)
- **Files created:** 10 (+2 modified)
- **Tests:** 10/10 green (RepositoryH2 3, Api 4, Restart 1, HealthCheck 2)

## Accomplishments
- `MockEndpoint` aggregate (D-01/D-02/D-08): stable top-level columns (`method`/`path`/`priority`/`enabled`), `@JdbcTypeCode(SqlTypes.JSON)` `config` column mapped to the `MockConfig` record (not a raw String → avoids Pitfall 4 double-escaping), plus `@Version` optimistic lock and `@CreatedDate`/`@LastModifiedDate` auditing.
- `MockEndpointRepository` storage seam (DATA-02) keeps the app dialect-agnostic ("H2 now, PostgreSQL later").
- Single portable Flyway `V1__init.sql`: `mock_endpoint` table, `idx_mock_endpoint_method_path` (unique) + `idx_mock_endpoint_enabled`, and the `GET /hello` seed (D-09). `ddl-auto=validate` passes (no schema drift).
- `/api/endpoints` admin slice (D-06): list, get-by-id (404-bound via `EntityNotFoundException`), and validated create (201 + `Location`). JSON round-trips end-to-end over a real HTTP stack.
- Restart persistence proven (DATA-01): two independent contexts against the same temp file DB; the second reads back what the first wrote.

## Task Commits
1. **Task 1: aggregate + jsonb column + storage seam + Flyway V1 (TDD RED→GREEN)** - `10a6998` (feat)
2. **Task 2: /api/endpoints read/write + DTOs (TDD RED→GREEN)** - `dfbc0d8` (feat)
3. **Task 3: restart-persistence test on file-mode H2** - `fec6d99` (test)

## Files Created/Modified
- `domain/MockEndpoint.java` - aggregate root (jsonb config + audit + @Version)
- `domain/MockConfig.java` - evolvable JSON record (`@JsonIgnoreProperties(ignoreUnknown=true)`)
- `repository/MockEndpointRepository.java` - JPA storage seam
- `admin/MockEndpointController.java` - `/api/endpoints` GET/GET{id}/POST
- `admin/dto/CreateMockEndpointRequest.java` - `@NotBlank` method/path (ASVS V5)
- `admin/dto/MockEndpointResponse.java` - read-only view (`from(MockEndpoint)`)
- `db/migration/V1__init.sql` - portable table + indexes + seed (`${jsonFormat}` placeholder)
- `pom.xml` - swapped `flyway-core` → `spring-boot-flyway` (autoconfig module)
- `application.yml` - added `spring.flyway.placeholders.jsonFormat: "FORMAT JSON"`
- 3 test classes (RepositoryH2, Api, Restart)

## Decisions Made
- **`spring-boot-flyway` autoconfig module**: in Boot 4, depending on `flyway-core` alone leaves migrations un-run (no Flyway banner, Hibernate `validate` then fails "missing table"). The autoconfiguration now lives in `org.springframework.boot:spring-boot-flyway`, which pulls `flyway-core` transitively.
- **Flyway placeholder for the JSON seed**: H2 stores a bare string literal in a JSON column as an escaped JSON *string* (Pitfall 4) and needs the SQL/JSON `FORMAT JSON` clause to parse it; PostgreSQL parses literals into `jsonb` natively and rejects `FORMAT JSON` as a value expression. No single literal works on both, so `${jsonFormat}` resolves to `FORMAT JSON` on H2 (application.yml) and to empty on PG (to be set by the 01-05 IT).
- **RANDOM_PORT + RestClient**: Boot 4 relocated both `@AutoConfigureMockMvc` and `TestRestTemplate`; a real-port `RestClient` exercises validation/Jackson/persistence end-to-end and matches how 01-04 ProblemDetail will be observed.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Flyway did not run — `spring-boot-flyway` autoconfig module missing**
- **Found during:** Task 1 (GREEN attempt — `Schema validation: missing table [mock_endpoint]` despite V1 on classpath).
- **Issue:** 01-01 added only `flyway-core`. Boot 4 split autoconfig into per-tech modules; without `spring-boot-flyway` the migration never executes.
- **Fix:** Replaced the `flyway-core` dependency with `org.springframework.boot:spring-boot-flyway` (BOM-managed; brings `flyway-core` transitively). Kept `flyway-database-postgresql`.
- **Files modified:** pom.xml
- **Verification:** Flyway logs "Successfully applied 1 migration"; `validate` passes.
- **Committed in:** 10a6998

**2. [Rule 3 - Blocking] JSON seed not portable across H2/PG (RESEARCH V1 example is buggy on H2)**
- **Found during:** Task 1 (GREEN — `Could not deserialize string to java type: class MockConfig`).
- **Issue:** The RESEARCH `V1__init.sql` seeds with a bare `'{...}'` literal. On H2 this is stored as an escaped JSON string, so Hibernate cannot deserialize it back to the record. `CAST(... AS JSON)` behaves the same on H2; only `FORMAT JSON` parses — but PG rejects `FORMAT JSON` as a value expression.
- **Fix:** Introduced Flyway placeholder `${jsonFormat}` in the seed; `application.yml` sets it to `FORMAT JSON` (H2). The 01-05 PG IT must override `spring.flyway.placeholders.jsonFormat=""`.
- **Files modified:** src/main/resources/db/migration/V1__init.sql, src/main/resources/application.yml
- **Verification:** RepositoryH2Test JSON round-trip + seed-read pass.
- **Committed in:** 10a6998
- **Carry-forward for 01-05:** set the placeholder to empty in the PG integration test's properties.

**3. [Rule 3 - Blocking] `TestRestTemplate` absent from Boot 4 (`org.springframework.boot.test.web.client` gone)**
- **Found during:** Task 2 (test compile).
- **Issue:** The plan's Task 2 behavior specified MockMvc; the MockMvc test-autoconfigure module (and `TestRestTemplate`) were relocated/removed in Boot 4.
- **Fix:** Drove `MockEndpointApiTest` over a `@SpringBootTest(RANDOM_PORT)` real server with Spring `RestClient` (using `.exchange()` to read error statuses without throwing).
- **Files modified:** src/test/java/com/mockboard/admin/MockEndpointApiTest.java
- **Verification:** 4/4 API tests pass.
- **Committed in:** dfbc0d8

**4. [Rule 2 - Minor] `PersistenceRestartTest` datasource override precedence**
- **Found during:** Task 3 (first run logged `jdbc:h2:file:./data/mockboard` — the override was ignored).
- **Issue:** `SpringApplicationBuilder.properties(...)` ranks below `application.yml`, so the test silently ran against the shared `./data` DB rather than the `@TempDir` (false-pass risk).
- **Fix:** Passed the URL/ports as command-line args via `.run("--spring.datasource.url=...")` (highest precedence).
- **Files modified:** src/test/java/com/mockboard/PersistenceRestartTest.java
- **Verification:** Log confirms the temp-dir DB; both contexts share it; test passes.
- **Committed in:** fec6d99

---

**Total deviations:** 4 (3 Rule 3 - blocking, 1 Rule 2 - minor). All are Boot 4 generational drift or dual-engine JSON portability — none change scope.
**Correction to 01-01 "frozen pom/application.yml":** 01-02 had to touch both (Flyway autoconfig dependency + JSON-seed placeholder). The dependency surface is now correct for Flyway under Boot 4.

## TDD Gate Compliance
- **Task 1:** RED — domain + repo + test with no migration → context fails `validate` (missing table, 3 errors). GREEN — V1 migration (after fixing the two blocking deviations) makes all 3 pass.
- **Task 2:** RED proven by the negative paths (400 on blank method via `@Valid`; non-2xx on unknown id) plus the create/list assertions; GREEN after the controller + DTOs.
- **Task 3:** auto (verification test); strengthened to use a real temp file DB (no `jdbc:h2:mem`).

## Issues Encountered
All resolved under Deviations. The recurring theme is Spring Boot 4's autoconfig modularization (Flyway, MockMvc, TestRestTemplate) and H2-vs-PG JSON literal semantics.

## Next Phase Readiness
- **01-04 (ProblemDetail + OpenAPI):** `EntityNotFoundException` is thrown by `GET /api/endpoints/{id}` and currently surfaces as a non-2xx error; 01-04 should map it to a 404 ProblemDetail and shape 400 validation bodies.
- **01-05 (Testcontainers PG IT):** reuse `V1__init.sql` unchanged but set `spring.flyway.placeholders.jsonFormat=""` so the seed literal parses natively on PostgreSQL.
- **01-03 (dual connector):** unaffected; persistence/API slice is independent.

## Self-Check: PASSED
- Files verified on disk: MockEndpoint.java, MockConfig.java, MockEndpointRepository.java, MockEndpointController.java, V1__init.sql ✓
- Commits verified: 10a6998, dfbc0d8, fec6d99 ✓
- Full H2 suite: 10 tests, 0 failures ✓

---
*Phase: 01-persistence-foundation*
*Completed: 2026-06-21*

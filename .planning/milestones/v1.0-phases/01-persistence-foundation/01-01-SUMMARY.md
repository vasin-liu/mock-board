---
phase: 01-persistence-foundation
plan: 01
subsystem: infra
tags: [spring-boot-4, jdk21, graalvm, maven, h2, flyway, actuator, springdoc, virtual-threads]

requires: []
provides:
  - Maven project scaffold (Spring Boot 4.1.0 parent, JDK 21 toolchain)
  - All backend + test dependency coordinates (web, data-jpa, validation, actuator, flyway, h2, postgresql, springdoc 3.0.3, testcontainers, rest-assured)
  - MockBoardApplication entry point + PersistenceConfig (@EnableJpaAuditing)
  - Full-stack application.yml (H2 file MODE=PostgreSQL + JSONB INIT, virtual threads, Flyway, server.port/mock.port keys, Actuator health,info, security hardening)
  - Process-scoped JDK 21 build entrypoints (build.ps1/build.sh + toolchains.xml)
  - Surefire/Failsafe split for *Test vs *IT
affects: [01-02, 01-03, 01-04, 01-05, 01-06]

tech-stack:
  added: [Spring Boot 4.1.0, Spring Framework 7, Hibernate ORM 7.4, Tomcat 11, Flyway 11, H2 2.4, springdoc-openapi 3.0.3, Testcontainers 2.0.5, rest-assured 5.5.7, Maven Wrapper 3.3.4]
  patterns: [process-scoped JAVA_HOME via build scripts, Maven toolchains for JDK pinning, surefire/failsafe unit-vs-integration split, Flyway-owned schema with ddl-auto=validate]

key-files:
  created:
    - pom.xml
    - toolchains.xml
    - build.ps1
    - build.sh
    - mvnw
    - mvnw.cmd
    - .mvn/wrapper/maven-wrapper.properties
    - src/main/java/com/mockboard/MockBoardApplication.java
    - src/main/java/com/mockboard/config/PersistenceConfig.java
    - src/main/resources/application.yml
    - src/test/java/com/mockboard/HealthCheckTest.java
  modified:
    - .gitignore

key-decisions:
  - "springdoc-openapi pinned to 3.0.3 (latest v3.0.x, the Boot 4 / Spring 7 line)"
  - "Testcontainers 2.0.5 (Boot 4.1 BOM) renamed modules to testcontainers-postgresql / testcontainers-junit-jupiter"
  - "rest-assured is not BOM-managed in Boot 4.1 — pinned 5.5.7 explicitly"
  - "Maven wrapper generated as only-script type (no committed jar; .gitignore blocks *.jar)"
  - "HealthCheckTest uses RANDOM_PORT + RestClient; @AutoConfigureMockMvc is not in Boot 4 starter-test"

patterns-established:
  - "Build always via ./build.ps1 / ./build.sh so Maven core runs on GraalVM JDK 21 (process-scoped JAVA_HOME, global env untouched)"
  - "JDK pinned via toolchains.xml (-t toolchains.xml) — vendor graalvm, zulu fallback"

requirements-completed: [DATA-03]

duration: 25min
completed: 2026-06-21
---

# Phase 1 Plan 01: Maven Scaffold & Bootable Spring Boot 4.1 Skeleton Summary

**Bootable Spring Boot 4.1.0 + JDK 21 (GraalVM) skeleton — Maven project, all backend/test dependency coordinates, hardened full-stack application.yml, and an /actuator/health=UP integration test (success criterion 1).**

## Performance

- **Duration:** ~25 min
- **Completed:** 2026-06-21
- **Tasks:** 3 (Task 3 was TDD: RED → GREEN)
- **Files created:** 11 (+1 modified)

## Accomplishments
- Established the JDK 21 toolchain via process-scoped `build.ps1`/`build.sh` + `toolchains.xml` (GraalVM-for-JDK 21, Zulu fallback) — global `JAVA_HOME` never modified.
- `pom.xml` fixes the entire downstream dependency surface (Spring Boot 4.1.0 parent, web/data-jpa/validation/actuator, Flyway core+postgresql, H2, postgresql driver, springdoc 3.0.3, Testcontainers, rest-assured) plus surefire/failsafe split — so Wave 2/3 plans need not touch pom.xml or application.yml.
- `application.yml` wires H2 file mode (`MODE=PostgreSQL` + JSONB INIT domain), virtual threads, Flyway, `server.port`/`mock.port` keys (D-04), Actuator `health,info`, and ASVS security hardening (H2 console off, no stacktrace/message leakage).
- `HealthCheckTest` proves boot + `/actuator/health` UP on a real embedded server (success criterion 1).

## Task Commits

1. **Task 1: JDK 21 toolchain + process-scoped build scripts** - `11e287a` (chore)
2. **Task 2: Maven scaffold, dependency coordinates, app entry** - `84fa7c2` (feat)
3. **Task 3 (RED): failing health + mock.port test** - `8b69152` (test)
4. **Task 3 (GREEN): full-stack application.yml** - `7912c5c` (feat)

## Files Created/Modified
- `pom.xml` - Spring Boot 4.1.0 parent, JDK 21, all deps + surefire/failsafe + toolchains plugin
- `toolchains.xml` - JDK 21 (graalvm + zulu fallback) pinning
- `build.ps1` / `build.sh` - process-scoped JAVA_HOME → GraalVM 21; prefer mvnw, fall back to mvn
- `mvnw` / `mvnw.cmd` / `.mvn/wrapper/maven-wrapper.properties` - Maven 3.9.3 wrapper (only-script)
- `src/main/java/com/mockboard/MockBoardApplication.java` - `@SpringBootApplication` entry
- `src/main/java/com/mockboard/config/PersistenceConfig.java` - `@EnableJpaAuditing`
- `src/main/resources/application.yml` - full-stack config
- `src/test/java/com/mockboard/HealthCheckTest.java` - boot + health UP + mock.port assertion
- `.gitignore` - target/, data/, *.mv.db, node_modules/, IDE files

## Decisions Made
- **springdoc 3.0.3**: confirmed via Maven Central metadata as the latest v3.0.x; v2.x is Boot 3-only.
- **Testcontainers 2.x module rename**: Boot 4.1.0 manages Testcontainers 2.0.5, whose modules are `testcontainers-postgresql` / `testcontainers-junit-jupiter` (not the old `postgresql`/`junit-jupiter`).
- **rest-assured 5.5.7**: not BOM-managed in Boot 4.1; pinned explicitly (test-scope, optional — MockMvc/RestClient remain primary).
- **Maven wrapper only-script**: avoids committing `maven-wrapper.jar` since `.gitignore` blocks `*.jar`.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Testcontainers 2.x module coordinates**
- **Found during:** Task 2 (pom resolution)
- **Issue:** Plan/RESEARCH used `org.testcontainers:postgresql` & `:junit-jupiter` (TC 1.20 coords). Boot 4.1.0 BOM manages Testcontainers 2.0.5, which renamed modules — those coords have no managed version → POM read failure.
- **Fix:** Switched to `org.testcontainers:testcontainers-postgresql` and `testcontainers-junit-jupiter` (present in the 2.0.5 BOM).
- **Files modified:** pom.xml
- **Verification:** `mvn -DskipTests compile` resolves and succeeds.
- **Committed in:** 84fa7c2

**2. [Rule 3 - Blocking] rest-assured not BOM-managed (RESEARCH A4 wrong)**
- **Found during:** Task 2 (pom resolution)
- **Issue:** Boot 4.1.0 BOM does not manage `io.rest-assured:rest-assured` (0 mentions) → missing-version POM error.
- **Fix:** Pinned `5.5.7` explicitly (test scope).
- **Files modified:** pom.xml
- **Verification:** POM resolves; compile/test succeed.
- **Committed in:** 84fa7c2

**3. [Rule 3 - Blocking] @AutoConfigureMockMvc absent from Boot 4 starter-test**
- **Found during:** Task 3 (test compile)
- **Issue:** Boot 4 modularized MockMvc test auto-configuration out of `spring-boot-starter-test`; `org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc` does not resolve.
- **Fix:** Rewrote HealthCheckTest to use `@SpringBootTest(RANDOM_PORT)` + `local.server.port` + Spring `RestClient` (a real HTTP round-trip), avoiding the test-autoconfigure module.
- **Files modified:** src/test/java/com/mockboard/HealthCheckTest.java
- **Verification:** Test compiles and passes (2 tests).
- **Committed in:** 8b69152 / 7912c5c

**4. [Rule 3 - Blocking] build.ps1/build.sh mvnw fallback**
- **Found during:** Task 1 (verification before wrapper existed)
- **Issue:** Build scripts call `mvnw`, but the wrapper is generated in Task 2 — Task 1's `build.ps1 -version` would have no wrapper.
- **Fix:** Scripts prefer `mvnw`/`mvnw.cmd` and fall back to PATH `mvn` for first bootstrap.
- **Files modified:** build.ps1, build.sh
- **Verification:** `build.ps1 -version` reports Java 21.0.11 (GraalVM).
- **Committed in:** 11e287a

---

**Total deviations:** 4 auto-fixed (all Rule 3 - blocking, mostly Spring Boot 4 generational/version drift vs. RESEARCH assumptions).
**Impact on plan:** No scope change. All success criteria met; the dependency surface for Wave 2/3 is correct (TC 2.x coords, rest-assured pinned). RESEARCH assumptions A4 (rest-assured BOM) corrected.

## TDD Gate Compliance
Task 3 followed RED (`8b69152`, test commit, failing on unresolved `mock.port`) → GREEN (`7912c5c`, feat commit, application.yml makes it pass). No refactor needed. Note: a plain health-UP assertion passed on Spring Boot defaults, so the test was strengthened to assert the D-04 `mock.port` key to produce a meaningful RED.

## Issues Encountered
None beyond the version/coordinate drift documented under Deviations (all resolved).

## User Setup Required
None — JDK 21 (GraalVM) is already installed locally; build runs via `./build.ps1`. (The plan's `user_setup` entry documents the pre-existing GraalVM 21 install at `E:\Home\vasin.GENSOKYO\sdk\graalvm-jdk-21.0.11+9.1`; no new setup required.)

## Next Phase Readiness
- pom.xml and application.yml are frozen for Wave 2/3 (no further edits expected from 01-02/01-03/01-04/01-05; 01-06 adds frontend-maven-plugin to pom.xml).
- Ready for 01-02 (MockEndpoint aggregate + Flyway V1 + /api/endpoints), 01-03 (dual connector), 01-06 (frontend + Docker).

## Self-Check: PASSED
- Files verified on disk: pom.xml, MockBoardApplication.java, application.yml, HealthCheckTest.java ✓
- Commits verified: 11e287a, 84fa7c2, 8b69152, 7912c5c ✓
- HealthCheckTest: 2 tests, 0 failures ✓

---
*Phase: 01-persistence-foundation*
*Completed: 2026-06-21*

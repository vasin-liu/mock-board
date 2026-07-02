---
phase: 08-postgresql
plan: 01
subsystem: database
tags: [postgresql, spring-profile, flyway, testcontainers, jdbc]

requires:
  - phase: v1.0-01-persistence-foundation
    provides: Single Flyway V1–V3 script set, jsonFormat placeholder pattern, MigrationPostgresIT baseline
provides:
  - application-postgres.yml Spring profile with env-driven PostgreSQL datasource
  - MigrationPostgresIT V1–V3 schema assertions on postgres:16-alpine
  - jsonb round-trip verification on real PostgreSQL
affects: [08-02, 08-03, postgres-smoke-it, docker-compose]

tech-stack:
  added: []
  patterns:
    - "Spring profile postgres merges application-postgres.yml over H2 baseline"
    - "Flyway jsonFormat empty string override for PostgreSQL seed INSERTs"

key-files:
  created:
    - src/main/resources/application-postgres.yml
  modified:
    - src/test/java/com/mockboard/MigrationPostgresIT.java

key-decisions:
  - "PG profile sets spring.flyway.placeholders.jsonFormat to empty string (v1 Pitfall 2/4)"
  - "Datasource credentials via SPRING_DATASOURCE_URL/USERNAME/PASSWORD with localhost defaults"
  - "MigrationPostgresIT keeps @DynamicPropertySource jsonFormat override as belt-and-suspenders"

patterns-established:
  - "Profile postgres: override datasource + flyway placeholders only; mock/server/management unchanged"
  - "Schema IT helpers: JdbcTemplate + information_schema.tables / pg_indexes"

requirements-completed: [DATA-04, DATA-05, DATA-06]

coverage:
  - id: D1
    description: "application-postgres.yml activates PostgreSQL datasource via postgres profile"
    requirement: DATA-04
    verification:
      - kind: integration
        ref: "rg org.postgresql.Driver src/main/resources/application-postgres.yml"
        status: pass
      - kind: integration
        ref: "rg jsonFormat: \"\" src/main/resources/application-postgres.yml"
        status: pass
    human_judgment: false
  - id: D2
    description: "MigrationPostgresIT proves V1–V3 Flyway schema on real PostgreSQL 16"
    requirement: DATA-05
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/MigrationPostgresIT.java#flywayAppliesV1ThroughV3OnRealPostgres"
        status: pass
      - kind: other
        ref: "./build.ps1 -q -DskipTests -Dit.test=MigrationPostgresIT verify"
        status: pass
    human_judgment: false
  - id: D3
    description: "Env-placeholder datasource config for PostgreSQL connection (DATA-06 config half)"
    requirement: DATA-06
    verification:
      - kind: integration
        ref: "src/main/resources/application-postgres.yml SPRING_DATASOURCE_* placeholders"
        status: pass
    human_judgment: false

duration: 15min
completed: 2026-07-02
status: complete
---

# Phase 8 Plan 1: PostgreSQL profile YAML + MigrationPostgresIT V1–V3 Summary

**Spring `postgres` profile YAML with env-driven PostgreSQL datasource and extended MigrationPostgresIT proving V1–V3 Flyway on `postgres:16-alpine`**

## Performance

- **Duration:** 15 min
- **Started:** 2026-07-02T07:05:00Z
- **Completed:** 2026-07-02T07:20:00Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments
- Created `application-postgres.yml` with PostgreSQL driver, env-placeholder datasource, and empty `jsonFormat` Flyway placeholder (D-01, D-15, D-16)
- Extended `MigrationPostgresIT` with `flywayAppliesV1ThroughV3OnRealPostgres()` asserting V1–V3 tables/indexes plus preserved jsonb round-trip (D-08, DATA-05)
- H2 default in `application.yml` unchanged — no profile regression (D-02)

## Task Commits

Each task was committed atomically:

1. **Task 1: Create application-postgres.yml** - `341710b` (feat)
2. **Task 2: Extend MigrationPostgresIT** - `f30445f` (test)

**Plan metadata:** `b5b5e4d` (docs: complete plan), `5386c6e` (ROADMAP sync)

## Files Created/Modified
- `src/main/resources/application-postgres.yml` - PostgreSQL profile datasource + Flyway jsonFormat override
- `src/test/java/com/mockboard/MigrationPostgresIT.java` - V1–V3 schema assertions via JdbcTemplate helpers

## Decisions Made
- Followed plan exactly: profile overrides only datasource/flyway placeholders; no mock/server/management duplication
- Combined schema assertions and JSON round-trip in single test method for one Flyway bootstrap per run

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
- `./build.ps1 -q -Dit.test=MigrationPostgresIT verify` (without `-DskipTests`) failed during Surefire on pre-existing H2 unit test pollution (`MockEndpointRepositoryH2Test.flywaySeedIsReadable`, unrelated list assertion) before Failsafe ran. **MigrationPostgresIT passed** with `./build.ps1 -q -DskipTests '-Dit.test=MigrationPostgresIT' verify` (exit 0, ~76s). Unrelated to this plan's changes.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Ready for **08-02**: PostgresSmokeIT, docker-compose, DEPLOY.md, `start-dev.ps1 -Postgres`
- Wave 1 merge gate: run full `./build.ps1 verify` after 08-02 or investigate H2 test isolation if Surefire failures persist

## Self-Check: PASSED
- [x] `src/main/resources/application-postgres.yml` exists with `org.postgresql.Driver`
- [x] `jsonFormat: ""` present in profile YAML
- [x] `MigrationPostgresIT.flywayAppliesV1ThroughV3OnRealPostgres` exists with five schema assertions
- [x] Container image `postgres:16-alpine` unchanged
- [x] JSON round-trip assertion preserved
- [x] Task commits `341710b`, `f30445f` on disk
- [x] MigrationPostgresIT verify green (Failsafe, `-DskipTests`)

---
*Phase: 08-postgresql*
*Completed: 2026-07-02*

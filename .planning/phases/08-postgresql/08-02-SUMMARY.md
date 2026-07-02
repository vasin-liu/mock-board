---
phase: 08-postgresql
plan: 02
subsystem: testing
tags: [postgresql, testcontainers, integration-test, h2-default, actuator]

requires:
  - phase: 08-postgresql
    provides: application-postgres.yml Spring profile from plan 08-01
provides:
  - PostgresSmokeIT end-to-end admin+mock chimney on real PostgreSQL
  - ProfileDatasourceIT H2 default regression when postgres profile absent
  - Actuator health DB UP assertion on PostgreSQL
affects: [08-03, docker-compose, deploy-docs]

tech-stack:
  added: []
  patterns:
    - "PostgresSmokeIT: @ActiveProfiles postgres + @ServiceConnection + dual RestClient ports"
    - "ProfileDatasourceIT: default context asserts H2 DatabaseProductName"

key-files:
  created:
    - src/test/java/com/mockboard/PostgresSmokeIT.java
    - src/test/java/com/mockboard/ProfileDatasourceIT.java
  modified: []

key-decisions:
  - "PostgresSmokeIT sets management.endpoint.health.show-components=always in @DynamicPropertySource for db component assertion (test-only)"
  - "ProfileDatasourceIT uses *IT suffix for Failsafe consistency with phase PG ITs"

patterns-established:
  - "PG smoke chimney: admin POST /api/endpoints then mock GET on separate mock.port"
  - "H2 default guard: DataSource metadata product name without @ActiveProfiles"

requirements-completed: [DATA-04, DATA-05, DATA-06, DATA-07]

coverage:
  - id: D1
    description: "PostgreSQL profile boots, persists endpoint via admin API, mock plane returns 200"
    requirement: DATA-04
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/PostgresSmokeIT.java#createEndpointOnPostgresAndDispatch"
        status: pass
    human_judgment: false
  - id: D2
    description: "Flyway + runtime vertical slice beyond migration-only IT on real PG"
    requirement: DATA-05
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/PostgresSmokeIT.java#createEndpointOnPostgresAndDispatch"
        status: pass
    human_judgment: false
  - id: D3
    description: "Actuator /actuator/health reports UP with db component on PostgreSQL"
    requirement: DATA-06
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/PostgresSmokeIT.java#actuatorHealthReportsUpOnPostgres"
        status: pass
    human_judgment: false
  - id: D4
    description: "Default profile (no postgres) still binds H2 datasource"
    requirement: DATA-07
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/ProfileDatasourceIT.java#defaultProfileUsesH2Datasource"
        status: pass
    human_judgment: false

duration: 20min
completed: 2026-07-02
status: complete
---

# Phase 8 Plan 2: PostgresSmokeIT + ProfileDatasourceIT Summary

**PostgreSQL vertical-slice IT (admin persist → mock dispatch + actuator DB health) and H2-default regression IT**

## Performance

- **Duration:** 20 min
- **Tasks:** 2
- **Files created:** 2

## Accomplishments

- `PostgresSmokeIT` proves full chimney on `postgres:16-alpine` Testcontainers with `@ActiveProfiles("postgres")`
- `actuatorHealthReportsUpOnPostgres` asserts aggregate UP and `db` component UP
- `ProfileDatasourceIT` locks in H2 as default when postgres profile is not active

## Task Commits

1. **Task 1: PostgresSmokeIT** — `7f6f0c8` (test)
2. **Task 2: ProfileDatasourceIT** — `9054527` (test)

## Files Created

- `src/test/java/com/mockboard/PostgresSmokeIT.java` — PG admin+mock chimney + actuator health
- `src/test/java/com/mockboard/ProfileDatasourceIT.java` — H2 default regression

## Decisions Made

- Test-only `management.endpoint.health.show-components=always` in PostgresSmokeIT to assert `db` without changing production YAML

## Deviations from Plan

None — plan executed as written.

## Issues Encountered

- Initial executor subagent connection dropped after creating files; orchestrator completed commits and SUMMARY inline.

## Next Phase Readiness

- Ready for 08-03 (docker-compose, DEPLOY.md, `start-dev.ps1 -Postgres`)

---
*Phase: 08-postgresql*
*Completed: 2026-07-02*

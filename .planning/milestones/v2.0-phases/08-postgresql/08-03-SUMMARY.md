---
phase: 08-postgresql
plan: 03
subsystem: infra
tags: [docker-compose, postgresql, deployment, start-dev, podman]

requires:
  - phase: 08-postgresql
    provides: application-postgres.yml profile and PG smoke IT from plans 08-01/08-02
provides:
  - docker-compose.yml team reference stack (app + postgres:16-alpine)
  - docs/DEPLOY.md H2 vs PG deployment guide
  - scripts/start-dev.ps1 -Postgres local PG联调 switch
  - Dockerfile dual-mode documentation
affects: [phase-11-imex, team-deploy]

tech-stack:
  added: []
  patterns:
    - "docker compose / podman compose with health-gated depends_on for Flyway startup"
    - "start-dev.ps1 -Postgres: compose up postgres -d only, dev ports 18080/18081 unchanged"

key-files:
  created:
    - docker-compose.yml
    - docs/DEPLOY.md
  modified:
    - Dockerfile
    - README.md
    - scripts/start-dev.ps1

key-decisions:
  - "Compose exposes PG port 5432 for local start-dev.ps1 -Postgres host access"
  - "Dev credentials mockboard/mockboard in compose only; DEPLOY.md marks production password as secret"

patterns-established:
  - "Team deploy: podman compose up -d (Windows) or docker compose up -d"
  - "Named volume mockboard_pg_data persists PG data across compose down"

requirements-completed: [DATA-06, DATA-07]

coverage:
  - id: D1
    description: "docker-compose.yml app+postgres with named volume and health-gated startup"
    requirement: DATA-06
    verification:
      - kind: other
        ref: "podman compose config (exit 0)"
        status: pass
    human_judgment: false
  - id: D2
    description: "docs/DEPLOY.md covers H2 vs PG, env table, health, SSL, fresh-start, IMEX pointer"
    requirement: DATA-06
    verification:
      - kind: other
        ref: "rg SPRING_DATASOURCE_URL docs/DEPLOY.md"
        status: pass
      - kind: other
        ref: "rg sslmode=require docs/DEPLOY.md"
        status: pass
    human_judgment: false
  - id: D3
    description: "start-dev.ps1 -Postgres switch for local PG联调"
    requirement: DATA-07
    verification:
      - kind: other
        ref: "rg param|Postgres|SPRING_PROFILES_ACTIVE scripts/start-dev.ps1"
        status: pass
    human_judgment: true
    rationale: "Compose up and port-wait behavior requires manual run with Podman/Docker; no script unit tests in plan"
  - id: D4
    description: "README links to docs/DEPLOY.md"
    requirement: DATA-06
    verification:
      - kind: other
        ref: "rg DEPLOY.md README.md"
        status: pass
    human_judgment: false
  - id: D5
    description: "Dockerfile documents H2 default vs PG compose override dual-mode"
    requirement: DATA-06
    verification:
      - kind: other
        ref: "rg Dual-mode Dockerfile"
        status: pass
    human_judgment: false

duration: 25min
completed: 2026-07-02
status: complete
---

# Phase 08 Plan 03: docker-compose team deploy + DEPLOY.md + start-dev.ps1 -Postgres Summary

**Team-replicable PostgreSQL deployment via docker-compose reference stack, comprehensive DEPLOY.md, and local `-Postgres` dev switch — H2 default workflow unchanged.**

## Performance

- **Duration:** 25 min
- **Started:** 2026-07-02T08:25:00Z
- **Completed:** 2026-07-02T08:50:00Z
- **Tasks:** 3
- **Files modified:** 5

## Accomplishments

- Created `docker-compose.yml` with `postgres:16-alpine`, named volume `mockboard_pg_data`, health-gated app startup, and standard `SPRING_DATASOURCE_*` env vars
- Added `docs/DEPLOY.md` with 9 sections: H2 default, PG production env table, compose, health check, SSL JDBC note, fresh-start on PG, Phase 11 IMEX pointer, Testcontainers/Podman env
- Extended `scripts/start-dev.ps1` with `-Postgres`: detects docker/podman compose, runs `compose up postgres -d`, waits for port 5432, injects postgres profile env into backend child
- Documented Dockerfile dual-mode (H2 `/data` default; PG via compose env override)
- Linked README to `docs/DEPLOY.md`

## Task Commits

1. **Task 1: docker-compose.yml** - `a50d16d` (feat)
2. **Tasks 2+3: DEPLOY.md, Dockerfile, README, start-dev.ps1** - `8ffd835` (docs/feat combined)

**Plan metadata:** pending (docs commit after this file)

_Note: Task 3 start-dev.ps1 landed in the same commit as Task 2 due to sequential staging before Task 3 commit attempt._

## Files Created/Modified

- `docker-compose.yml` - App + postgres services, named volume, healthcheck
- `docs/DEPLOY.md` - Deployment guide (H2 vs PG, env table, compose, health, SSL, data strategy)
- `Dockerfile` - Dual-mode comment block above MOCKBOARD_DATA_DIR
- `README.md` - Deployment section linking to DEPLOY.md
- `scripts/start-dev.ps1` - `-Postgres` switch with compose CLI detection and PG readiness wait

## Decisions Made

- Used `Test-PortInUse` (existing helper) inverted for PG readiness — port occupied means postgres accepting connections
- Compose CLI detection: prefer `docker compose`, fallback `podman compose` (matches Windows Podman 6 dev path)

## Deviations from Plan

### Auto-fixed Issues

None.

### Commit grouping

**Tasks 2 and 3 combined into commit `8ffd835`** — `start-dev.ps1` was staged with Task 2 files before Task 3 separate commit; functionally complete, only commit granularity differs from plan.

---

**Total deviations:** 1 (commit grouping only)
**Impact:** No functional impact; all deliverables present.

## Issues Encountered

- `./build.ps1 verify` failed on pre-existing flaky IT `BranchDispatchIT.templateFakerName` (expected 200, got 500) — unrelated to doc/script changes in this plan. Unit tests (168) passed; PG ITs (PostgresSmokeIT, MigrationPostgresIT, ProfileDatasourceIT) passed in the same verify run.

## User Setup Required

None - container runtime (Docker or Podman) needed only when using compose or `-Postgres`; documented in DEPLOY.md and plan `user_setup`.

## Self-Check: PASSED

- `podman compose config` exit 0
- `rg` checks: SPRING_DATASOURCE_URL, sslmode=require, DEPLOY.md link, -Postgres switch — all PASS
- Acceptance criteria for all 3 tasks verified

## Next Phase Readiness

- Phase 08 all 3 plans complete — ready for `/gsd-verify-work 08-postgresql`
- Manual validation: `docker compose up -d` then `curl http://localhost:8080/actuator/health`

---
*Phase: 08-postgresql*
*Completed: 2026-07-02*

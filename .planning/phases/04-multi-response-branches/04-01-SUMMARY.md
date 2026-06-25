---
phase: 04-multi-response-branches
plan: 01
subsystem: api
tags: [mockconfig, migration, responses, jpa-json]

requires:
  - phase: 03-multidimensional-matching
    provides: flat MockConfig matching rules and single static response
provides:
  - MockConfig.ResponseBranch and ResponseHeader nested records
  - responses[] document schema with Bean Validation
  - EndpointMigrationRunner legacy row merge (D-11)
  - create() auto-wrap for transitional clients
affects: [04-02, 04-03, 04-04, 04-05]

tech-stack:
  added: []
  patterns:
    - "Migration before RouteRegistry.rebuild() via injected runner"
    - "MockConfig.effective*() bridge for legacy-cleared rows"

key-files:
  created:
    - src/main/java/com/mockboard/admin/EndpointMigrationRunner.java
    - src/test/java/com/mockboard/admin/EndpointMigrationIT.java
  modified:
    - src/main/java/com/mockboard/domain/MockConfig.java
    - src/main/java/com/mockboard/admin/MockEndpointService.java
    - src/main/java/com/mockboard/engine/routing/RouteRegistry.java

key-decisions:
  - "RouteRegistry calls migrationRunner.migrateLegacyRows() before rebuild (not @Order alone)"
  - "ensureResponses() dual-writes legacy top-level fields on create for transitional engine reads"
  - "effectiveQueryRules/Body/etc. read default branch when legacy fields cleared"

patterns-established:
  - "Startup JSON migration idempotent when responses[] already populated"
  - "Duplicate method+path merge: survivor min priority, default branch = fewest conditions"

requirements-completed: [RESP-01]

duration: 45min
completed: 2026-06-25
---

# Phase 4 Plan 01 Summary

**MockConfig now carries embedded `responses[]` branches with a startup migration runner that merges legacy duplicate rows before routing rebuilds.**

## Performance

- **Duration:** ~45 min
- **Tasks:** 3
- **Files modified:** 5

## Accomplishments

- Extended `MockConfig` with `ResponseBranch`, `ResponseHeader`, and `responses[]` validation
- Created `EndpointMigrationRunner` for idempotent legacy merge (D-11)
- `MockEndpointService.create()` auto-wraps missing `responses[]` into a default branch
- `RouteRegistry` uses `effective*()` helpers and runs migration before first rebuild
- `EndpointMigrationIT` covers merge, single-row wrap, and idempotency

## Task Commits

1. **All tasks** - `b1e1d9d` (feat)

## Files Created/Modified

- `MockConfig.java` — responses[] schema + ensureResponses + effective* bridge
- `EndpointMigrationRunner.java` — legacy row merge at startup
- `MockEndpointService.java` — create auto-wrap
- `RouteRegistry.java` — migration ordering + effective field reads
- `EndpointMigrationIT.java` — migration integration tests

## Self-Check: PASSED

- `mvn -q -Dtest=EndpointMigrationIT,MockEndpointApiTest test` — GREEN

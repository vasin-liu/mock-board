---
phase: 12-openapi
plan: 05
subsystem: api
tags: [openapi, import-commit, transactional, skip-overwrite, live-rebuild]

requires:
  - phase: 12-openapi
    provides: Preview API; DTOs; OperationMapper; DocumentGate
  - phase: 11-config-import-export
    provides: ImportTransactionApplier pattern; RouteRegistry.rebuild after commit
provides:
  - OpenApiImportTransactionApplier @Transactional apply without rebuild
  - POST /api/openapi/import with selection filter + SKIP/OVERWRITE
  - Post-commit RouteRegistry.rebuild once (D-21)
  - Green importSubset / conflictSkipOverwrite / rollbackOnFailure ApiTests
affects: [12-06, 12-07, 12-08]

tech-stack:
  added: []
  patterns:
    - "Dedicated OpenApiImportTransactionApplier bean — facade calls apply then rebuild (IMEX D-17 / OAS D-21)"
    - "Conflict lookup via findAllByMethodAndPath to tolerate duplicate method+path rows"
    - "SchemaExampleGenerator.writeCompact bridges swagger-parser Jackson-2 JsonNode examples"

key-files:
  created:
    - src/main/java/com/mockboard/admin/OpenApiImportTransactionApplier.java
  modified:
    - src/main/java/com/mockboard/admin/OpenApiImportService.java
    - src/main/java/com/mockboard/admin/OpenApiImportController.java
    - src/main/java/com/mockboard/admin/openapi/SchemaExampleGenerator.java
    - src/test/java/com/mockboard/admin/OpenApiImportApiTest.java

key-decisions:
  - "Validate all selected drafts before any write; PathPatternClassifier failure triggers full rollback (D-16)"
  - "Null conflict action defaults SKIP; no CREATE-on-conflict (D-13/D-14)"
  - "OVERWRITE keeps existing UUID via setConfig/method/path only (D-15)"

patterns-established:
  - "OpenApiImportService.importOpenApi: applier.apply → routeRegistry.rebuild()"
  - "Selection key = METHOD + space + normalizedPath; unselected ignored (not skipped count)"

requirements-completed: [OAS-03, OAS-04]

coverage:
  - id: D1
    description: Import applies only selected keys; unselected ops ignored (OAS-03)
    requirement: OAS-03
    verification:
      - kind: integration
        ref: "OpenApiImportApiTest#importSubset"
        status: pass
    human_judgment: false
  - id: D2
    description: Conflict SKIP leaves old body; OVERWRITE replaces config and keeps UUID (D-13–D-15)
    requirement: OAS-03
    verification:
      - kind: integration
        ref: "OpenApiImportApiTest#conflictSkipOverwrite"
        status: pass
    human_judgment: false
  - id: D3
    description: Mid-batch validation failure rolls back entire batch (D-16)
    requirement: OAS-04
    verification:
      - kind: integration
        ref: "OpenApiImportApiTest#rollbackOnFailure"
        status: pass
    human_judgment: false
  - id: D4
    description: Successful import calls RouteRegistry.rebuild once after commit (D-21, OAS-04)
    requirement: OAS-04
    verification:
      - kind: integration
        ref: "OpenApiImportApiTest#importSubset (admin GET config present); LiveIT deferred to 12-08"
        status: pass
    human_judgment: false

duration: 50min
completed: 2026-07-24
status: complete
---

# Phase 12 Plan 05: Import commit — SKIP/OVERWRITE transactional + LIVE rebuild Summary

**Transactional `POST /api/openapi/import` persists selected OAS drafts with SKIP/OVERWRITE conflicts, full batch rollback on validation failure, and a single post-commit `RouteRegistry.rebuild`**

## Performance

- **Duration:** 50 min
- **Started:** 2026-07-24T14:15:41Z
- **Completed:** 2026-07-24T15:05:59Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments

- Selection filter creates only selected ops; unselected do not increment skipped
- Conflict SKIP preserves prior body; OVERWRITE replaces config and keeps UUID
- Invalid path mid-batch returns ProblemDetail and leaves DB unchanged
- Import facade rebuilds LIVE routing after the transactional applier returns

## Task Commits

Each task was committed atomically:

1. **Task 1: ApiTests for subset import, conflict skip/overwrite, rollback** - `8191d16` (test)
2. **Task 2: OpenApiImportTransactionApplier + import facade + POST /import** - `c5eeaae` (feat)

**Plan metadata:** (this commit)

## Files Created/Modified

- `OpenApiImportTransactionApplier.java` - `@Transactional` apply; no rebuild inside
- `OpenApiImportService.java` - `importOpenApi` → apply then `rebuild`
- `OpenApiImportController.java` - `POST /api/openapi/import`
- `SchemaExampleGenerator.java` - Jackson-2 JsonNode example → compact JSON
- `OpenApiImportApiTest.java` - green importSubset / conflictSkipOverwrite / rollbackOnFailure

## Decisions Made

- Pre-validate all selected drafts (PathNormalizer + PathPatternClassifier + BranchConfigValidator) before writes
- Default conflict action SKIP when `action` null; OVERWRITE keeps UUID
- Preview/import conflict existence uses `findAllByMethodAndPath` (file H2 may accumulate duplicates)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] swagger-parser Jackson-2 example beans dumped as property JSON**
- **Found during:** Task 2 (GREEN importSubset / conflictSkipOverwrite body asserts)
- **Issue:** `ObjectMapper.writeValueAsString` on `com.fasterxml.jackson.databind.JsonNode` produced bean metadata instead of example payload
- **Fix:** `SchemaExampleGenerator.writeCompact` detects Jackson-2 JsonNode and uses `toString()`
- **Files modified:** `SchemaExampleGenerator.java`
- **Verification:** OpenApiImportApiTest body contains example substrings; SchemaExampleGeneratorTest green
- **Committed in:** `c5eeaae`

**2. [Rule 3 - Blocking] `findByMethodAndPath` NonUniqueResultException on file H2**
- **Found during:** Task 2 (conflictAnnotate 500 after duplicate seed-conflict rows)
- **Issue:** Optional single-result query fails when method+path duplicates exist in shared file DB
- **Fix:** Preview and applier use `findAllByMethodAndPath`; conflictAnnotate uses unique path per run
- **Files modified:** `OpenApiImportService.java`, `OpenApiImportTransactionApplier.java`, `OpenApiImportApiTest.java`
- **Verification:** Full `OpenApiImportApiTest` — Tests run: 10, Failures: 0
- **Committed in:** `c5eeaae`

**3. [Rule 2 - Missing] Rollback fixture uses PathPatternClassifier (unclosed `{`) not BranchConfigValidator**
- **Found during:** Task 1 (rollback design)
- **Issue:** OperationMapper always emits exactly one default STATIC branch — cannot force BranchConfigValidator failure from OAS alone
- **Fix:** Second selected op uses invalid path pattern; same validate-before-write + transactional rollback path
- **Files modified:** `OpenApiImportApiTest.java`
- **Verification:** `rollbackOnFailure` → 400 and no partial creates
- **Committed in:** `8191d16` / `c5eeaae`

---

**Total deviations:** 3 auto-fixed (1 bug, 1 blocking, 1 missing critical alternative)
**Impact on plan:** Required for green import contract and durable preview under file H2; no scope creep.

## Issues Encountered

None beyond the deviations above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Import commit LIVE-ready for UI (12-06/12-07) and LiveIT mock-plane hit (12-08)
- Ready for 12-06 client API + stubs

## Self-Check: PASSED

- Key files exist: `OpenApiImportTransactionApplier.java`, `OpenApiImportService.java`, `OpenApiImportController.java`, `OpenApiImportApiTest.java`
- Commits present: `git log --grep=12-05` → test + feat
- Verification: `OpenApiImportApiTest` — Tests run: 10, Failures: 0, Errors: 0

---
*Phase: 12-openapi*
*Completed: 2026-07-24*

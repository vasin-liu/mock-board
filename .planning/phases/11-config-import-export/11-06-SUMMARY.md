---
phase: 11-config-import-export
plan: 06
subsystem: api
tags: [imex, import, MERGE, REPLACE, transactional, RouteRegistry, rebuild, Persistable]

requires:
  - phase: 11-config-import-export
    provides: Preview API + Imex DTOs + ImportValidationException + max-bytes (11-01..11-05)
provides:
  - ImportExportService.importPackage with post-commit RouteRegistry.rebuild
  - ImportTransactionApplier @Transactional MERGE/REPLACE apply
  - POST /api/import-export/import returning ImportResult
  - Green mergeAndReplace / replaceRollback / preserveIdRoundTrip / replaceDeletesOnlyEndpoints / importSettingsFalse
affects: [11-07, 11-08, 11-09]

tech-stack:
  added: []
  patterns:
    - "Facade importPackage → ImportTransactionApplier.apply (@Transactional) → registry.rebuild() once outside tx (D-17)"
    - "MockEndpoint Persistable + PrePersist UUID for assigned-id inserts; upsertWithoutRebuild for settings inside tx"

key-files:
  created:
    - src/main/java/com/mockboard/admin/ImportTransactionApplier.java
  modified:
    - src/main/java/com/mockboard/admin/ImportExportService.java
    - src/main/java/com/mockboard/admin/ImportExportController.java
    - src/main/java/com/mockboard/admin/GlobalSettingsService.java
    - src/main/java/com/mockboard/domain/MockEndpoint.java
    - src/test/java/com/mockboard/admin/ImportExportApiTest.java

key-decisions:
  - "Dedicated ImportTransactionApplier bean avoids Spring self-invocation defeating @Transactional"
  - "MockEndpoint drops GenerationType.UUID for PrePersist + Persistable.markNewForImport — assigned-id persist after REPLACE wipe"
  - "Settings use upsertWithoutRebuild inside tx; one rebuild after commit only"

patterns-established:
  - "POST /api/import-export/import: validate-all-then-write; REPLACE deleteAllInBatch endpoints only"
  - "LIVE rebuild: RouteRegistry.rebuild() exactly once after successful transactional apply returns"

requirements-completed: [IMEX-02, IMEX-03, IMEX-05]

coverage:
  - id: D1
    description: MERGE default OVERWRITE updates conflicting endpoint config with ImportResult counts
    requirement: IMEX-02
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportApiTest.java#mergeAndReplace"
        status: pass
    human_judgment: false
  - id: D2
    description: MERGE SKIP leaves local body unchanged; CREATE inserts new UUID on path conflict
    requirement: IMEX-02
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportApiTest.java#mergeAndReplace"
        status: pass
    human_judgment: false
  - id: D3
    description: REPLACE validation failure mid-batch returns 400 IMEX_VALIDATION and leaves DB unchanged
    requirement: IMEX-05
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportApiTest.java#replaceRollback"
        status: pass
    human_judgment: false
  - id: D4
    description: Preserve-ID REPLACE round-trip keeps UUID and mock plane is LIVE after rebuild
    requirement: IMEX-02
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportApiTest.java#preserveIdRoundTrip"
        status: pass
    human_judgment: false
  - id: D5
    description: REPLACE deletes mock_endpoint rows only; request_log rows remain
    requirement: IMEX-02
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportApiTest.java#replaceDeletesOnlyEndpoints"
        status: pass
    human_judgment: false
  - id: D6
    description: importSettings=false leaves local global settings unchanged
    requirement: IMEX-02
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportApiTest.java#importSettingsFalse"
        status: pass
    human_judgment: false

duration: 20min
completed: 2026-07-23
status: complete
---

# Phase 11 Plan 06: Import commit — MERGE/REPLACE transactional + LIVE rebuild Summary

**Transactional POST `/api/import-export/import` applies MERGE/REPLACE with per-conflict resolutions, rolls back on validation failure, and rebuilds `RouteRegistry` once after commit**

## Performance

- **Duration:** 20 min
- **Started:** 2026-07-23T15:07:21Z
- **Completed:** 2026-07-23T15:27:35Z
- **Tasks:** 2
- **Files modified:** 6

## Accomplishments

- `importPackage` facade + `ImportTransactionApplier` for D-10 all-or-nothing writes
- MERGE OVERWRITE/SKIP/CREATE; REPLACE `deleteAllInBatch` on endpoints only; `importSettings` gate
- Post-commit `routeRegistry.rebuild()` once (D-17); preserve-ID proven via mock-plane hit

## Task Commits

Each task was committed atomically:

1. **Task 1: ApiTests for merge, replace, rollback, preserve-ID** - `3f2d93c` (test)
2. **Task 2: importPackage transactional apply + rebuild + POST /import** - `617b734` (feat)

**Plan metadata:** (this commit)

## Files Created/Modified

- `src/main/java/com/mockboard/admin/ImportTransactionApplier.java` - `@Transactional` MERGE/REPLACE apply
- `src/main/java/com/mockboard/admin/ImportExportService.java` - `importPackage` + post-commit rebuild
- `src/main/java/com/mockboard/admin/ImportExportController.java` - POST `/import`
- `src/main/java/com/mockboard/admin/GlobalSettingsService.java` - `upsertWithoutRebuild`
- `src/main/java/com/mockboard/domain/MockEndpoint.java` - Persistable + PrePersist UUID
- `src/test/java/com/mockboard/admin/ImportExportApiTest.java` - import ApiTests

## Decisions Made

- Separate applier bean for transactional boundary (self-invocation safe)
- Drop `@GeneratedValue(UUID)` in favor of `@PrePersist` + `markNewForImport()` so assigned-id inserts persist instead of merge
- Settings write via `upsertWithoutRebuild` inside tx; rebuild only on facade after commit

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `@GeneratedValue(UUID)` + Persistable still threw Detached entity passed to persist**
- **Found during:** Task 2 (GREEN mergeAndReplace)
- **Issue:** Hibernate treated assigned-id persist as detached while Spring Data called `persist` via `isNew()`
- **Fix:** Remove `GenerationType.UUID`; assign id in `@PrePersist` when null; keep `Persistable.markNewForImport()` for pre-assigned inserts
- **Files modified:** `MockEndpoint.java`
- **Verification:** Full `ImportExportApiTest` 13/13 green
- **Committed in:** `617b734` (Task 2)

---

**Total deviations:** 1 auto-fixed (1 bug)
**Impact on plan:** Required for Pitfall 1 preserve-ID; no scope creep beyond entity id strategy.

## Issues Encountered

None beyond the assigned-id persist deviation above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Import commit API ready for UI wizard (11-07/11-08) and round-trip IT (11-09)
- Confirm-word「替换」 remains UI-only (D-09)

## LIVE rebuild approach

`ImportExportService.importPackage` calls `importTransactionApplier.apply(request)` (transaction commits on return), then `routeRegistry.rebuild()` exactly once. Settings use `upsertWithoutRebuild` so no mid-transaction rebuild. Proven by `preserveIdRoundTrip` mock-plane GET.

## Self-Check: PASSED

- [x] `11-06-SUMMARY.md` present after write
- [x] `git log --grep=11-06` shows test + feat commits
- [x] Plan verification: `ImportExportApiTest` 13/13 green
- [x] Acceptance: MERGE overwrite, REPLACE rollback, preserve-ID UUID + LIVE hit, request_log untouched

---
*Phase: 11-config-import-export*
*Completed: 2026-07-23*

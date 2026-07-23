---
phase: 11-config-import-export
plan: 05
subsystem: api
tags: [imex, preview, conflict, schemaVersion, PATH_METHOD, OVERWRITE]

requires:
  - phase: 11-config-import-export
    provides: Export API + ImexProperties + ImportValidationException + ConflictItem DTOs (11-02..11-04)
provides:
  - ImportExportService.previewPackage with ID-then-PATH_METHOD conflict detection
  - POST /api/import-export/preview read-only PreviewResponse
  - Green previewConflicts / previewPathMethodConflict / rejectSchemaVersion / previewReplaceReportsLocalCount
affects: [11-06, 11-07, 11-08]

tech-stack:
  added: []
  patterns:
    - "Preview is read-only: validate size/schema then map conflicts; never repository.save/delete"
    - "Conflict order D-06: ID match first, else method+normalizedPath; defaultAction OVERWRITE"

key-files:
  created: []
  modified:
    - src/main/java/com/mockboard/admin/ImportExportService.java
    - src/main/java/com/mockboard/admin/ImportExportController.java
    - src/test/java/com/mockboard/admin/ImportExportApiTest.java

key-decisions:
  - "conflictKey uses local endpoint UUID string for Resolution matching (RESEARCH prefer local id)"
  - "previewConflicts substitutes seeded local UUID into conflict-id.json — Hibernate @GeneratedValue rejects assigned-id save"

patterns-established:
  - "POST /api/import-export/preview returns PreviewResponse; schemaVersion!=1 → 400 IMEX_VALIDATION"
  - "Light-validate incoming paths/branches on preview without executing scripts"

requirements-completed: [IMEX-03, IMEX-04]

coverage:
  - id: D1
    description: Preview reports ID conflict with defaultAction OVERWRITE and leaves endpoint count unchanged
    requirement: IMEX-03
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportApiTest.java#previewConflicts"
        status: pass
    human_judgment: false
  - id: D2
    description: Preview reports PATH_METHOD conflict when method+path collide with different id
    requirement: IMEX-03
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportApiTest.java#previewPathMethodConflict"
        status: pass
    human_judgment: false
  - id: D3
    description: Unsupported schemaVersion on preview returns 400 ProblemDetail code IMEX_VALIDATION
    requirement: IMEX-04
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportApiTest.java#rejectSchemaVersion"
        status: pass
    human_judgment: false
  - id: D4
    description: REPLACE strategy preview reports localEndpointCount equal to current DB size without deletes
    requirement: IMEX-03
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportApiTest.java#previewReplaceReportsLocalCount"
        status: pass
    human_judgment: false

duration: 20min
completed: 2026-07-23
status: complete
---

# Phase 11 Plan 05: Preview API — ID then path+method conflicts Summary

**POST `/api/import-export/preview` validates schemaVersion/size and returns ID / PATH_METHOD conflicts with default OVERWRITE, without writing to the DB**

## Performance

- **Duration:** 20 min
- **Started:** 2026-07-23T14:42:46Z
- **Completed:** 2026-07-23T15:02:26Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments

- Read-only `previewPackage` with max-bytes gate, schemaVersion==1 gate, and light path/branch validation
- Conflict detection: ID first, then method+normalizedPath; `defaultAction=OVERWRITE`; `conflictKey` = local UUID
- ApiTests prove count-unchanged, ID vs PATH_METHOD types, REPLACE `localEndpointCount`, and IMEX_VALIDATION on schema 99

## Task Commits

Each task was committed atomically:

1. **Task 1: RED/GREEN preview and schema ApiTests** - `c4b3b65` (test)
2. **Task 2: previewPackage + POST /preview + size/schema gates** - `3ab0e74` (feat)

**Plan metadata:** `c8a7b76` (docs: complete plan)

## Files Created/Modified

- `src/main/java/com/mockboard/admin/ImportExportService.java` - `previewPackage` conflict detection + gates
- `src/main/java/com/mockboard/admin/ImportExportController.java` - POST `/preview`
- `src/test/java/com/mockboard/admin/ImportExportApiTest.java` - previewConflicts, previewPathMethodConflict, rejectSchemaVersion, previewReplaceReportsLocalCount

## Decisions Made

- Prefer local UUID as `conflictKey` for stable Resolution matching
- Substitute seeded UUID into `conflict-id.json` rather than assigned-id repository inserts (Hibernate merge / `@GeneratedValue` conflict)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Assigned-id seed incompatible with `@GeneratedValue(UUID)`**
- **Found during:** Task 1 (previewConflicts seed)
- **Issue:** `repository.save` with `setId(fixed UUID)` triggers merge → `ObjectOptimisticLockingFailureException`
- **Fix:** Seed via POST `/api/endpoints`, replace fixture id string with seeded UUID at runtime
- **Files modified:** `ImportExportApiTest.java`
- **Verification:** RED then GREEN `previewConflicts` after implementation
- **Committed in:** `c4b3b65` (Task 1)

---

**Total deviations:** 1 auto-fixed (1 bug)
**Impact on plan:** Same ID-conflict behavior; no scope creep. Fixture canonical UUID remains documentation anchor.

## Issues Encountered

None beyond the assigned-id seed deviation above. Import ApiTest stubs (`mergeAndReplace`, `replaceRollback`, `preserveIdRoundTrip`) remain 404 until 11-06 — pre-existing RED skeletons.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Preview contract ready for UI conflict table (11-07/11-08) and import commit (11-06)
- Import apply + REPLACE transaction still outstanding

## Self-Check: PASSED

- [x] `11-05-SUMMARY.md` present after write
- [x] `git log --grep=11-05` shows test + feat commits
- [x] Plan verification: four preview ApiTests green; import stubs still RED (out of plan scope)
- [x] Acceptance: count unchanged, BAD_REQUEST schema, ID vs PATH_METHOD types

---
*Phase: 11-config-import-export*
*Completed: 2026-07-23*

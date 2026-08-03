---
phase: 19-or-assert-groups
plan: 05
subsystem: api
tags: [json-assert, imex, assert-groups, serde, integration-test, junit]

requires:
  - phase: 19-or-assert-groups
    plan: 01
    provides: BodyRule.assertGroups wire field + BodyMatcher OR evaluation
  - phase: 19-or-assert-groups
    plan: 02
    provides: BranchConfigValidator assertGroups fail-loud on import path
provides:
  - BodyRuleJsonAssertSerdeTest multi-group D-01 golden
  - ImportExportRoundTripIT assertGroups export→import→live OR dispatch
  - ImportExportRoundTripIT empty inner group import rejection
  - docs/imex-compatibility.md assertGroups operator contract + pre-OR hazard
affects: []

tech-stack:
  added: []
  patterns:
    - "schemaVersion 1 additive assertGroups round-trip without bump (D-13)"
    - "IMEX import reuses BranchConfigValidator for group shape fail-loud"

key-files:
  created: []
  modified:
    - src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java
    - src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java
    - docs/imex-compatibility.md

key-decisions:
  - "Negative IT uses raw import document JSON (empty inner group) — create API would reject before export path"
  - "Pre-OR hazard documented as operator contract, not schemaVersion bump (D-13/D-14)"

patterns-established:
  - "IMEX round-trip IT pattern: assertGroups endpoint → export → wipe → import → GET restore + mock-plane OR hit"

requirements-completed: [OR-05]

coverage:
  - id: D1
    description: Jackson round-trips assertGroups multi-group D-01 wire shape on schemaVersion 1
    requirement: OR-05
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java#jsonAssertGroupsRoundTripsFromD01Example"
        status: pass
      - kind: unit
        ref: "mvn -q test -Dtest=BodyRuleJsonAssertSerdeTest"
        status: pass
    human_judgment: false
  - id: D2
    description: IMEX export→import preserves assertGroups and live OR dispatch hits second group
    requirement: OR-05
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java#jsonAssertGroupsRoundTrip"
        status: pass
      - kind: integration
        ref: "mvn -q -DskipTests failsafe:integration-test failsafe:verify -Dit.test=ImportExportRoundTripIT"
        status: pass
    human_judgment: false
  - id: D3
    description: Malformed assertGroups (empty inner group) fails import with IMEX_VALIDATION
    requirement: OR-05
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java#jsonAssertGroupsEmptyInnerGroupFailsImport"
        status: pass
    human_judgment: false
  - id: D4
    description: docs/imex-compatibility.md documents assertGroups additive field, fail-loud contract, pre-OR silent strip hazard, OpenAPI non-emission
    requirement: OR-05
    verification:
      - kind: other
        ref: "rg assertGroups docs/imex-compatibility.md"
        status: pass
    human_judgment: false

duration: 25min
completed: 2026-08-03
status: complete
---

# Phase 19 Plan 05: IMEX assertGroups Round-Trip + Fail-Loud Docs Summary

**schemaVersion 1 IMEX round-trip for assertGroups with serde golden, export→import→live OR IT, empty-group import rejection, and operator pre-OR hazard documentation (OR-05, D-13/D-14).**

## Performance

- **Duration:** 25 min
- **Started:** 2026-08-03T11:44:00Z
- **Completed:** 2026-08-03T12:09:00Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments

- Extended `BodyRuleJsonAssertSerdeTest` with D-01 multi-group deserialize/re-serialize golden; flat `asserts[]` test now asserts `assertGroups` stays null
- Added `ImportExportRoundTripIT.jsonAssertGroupsRoundTrip` — export, REPLACE wipe, re-import, restored `assertGroups`, live mock-plane hit when second OR group matches
- Added `jsonAssertGroupsEmptyInnerGroupFailsImport` negative case — HTTP 400 `IMEX_VALIDATION` via `BranchConfigValidator` on import
- Updated `docs/imex-compatibility.md` with assertGroups additive row, current-runtime fail-loud contract, pre-OR silent strip operator warning, and OpenAPI non-emission (MATCH-F05 deferred)

## Task Commits

Each task was committed atomically:

1. **Task 1: BodyRuleJsonAssertSerdeTest + ImportExportRoundTripIT assertGroups (D-13)** - `6af6071` (test)
2. **Task 2: Update docs/imex-compatibility.md operator contract (D-13/D-14)** - `5ad7214` (docs)

**Plan metadata:** `0b12cef` (docs: complete plan)

## Files Created/Modified

- `src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java` — D-01 multi-group serde golden
- `src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java` — assertGroups round-trip + empty-group import rejection
- `docs/imex-compatibility.md` — assertGroups operator contract, pre-OR hazard, round-trip + OpenAPI notes

## Decisions Made

- Negative import IT uses handcrafted package JSON (empty inner group) because admin create would reject before reaching export path
- Documented pre-OR hazard as operator contract per D-13; no schemaVersion bump or OAS assertGroups drafts per D-14

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 19 all five plans complete — ready for `/gsd-verify-work 19`
- OR-01..OR-05 requirements shipped across plans 01–05

## Self-Check: PASSED

- FOUND: src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java
- FOUND: src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java
- FOUND: docs/imex-compatibility.md
- FOUND: .planning/phases/19-or-assert-groups/19-05-SUMMARY.md
- FOUND: 6af6071, 5ad7214

---
*Phase: 19-or-assert-groups*
*Completed: 2026-08-03*

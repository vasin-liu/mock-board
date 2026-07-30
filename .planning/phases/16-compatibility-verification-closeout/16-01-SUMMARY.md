---
phase: 16-compatibility-verification-closeout
plan: 01
subsystem: testing
tags: [java, junit, imex, JSON_ASSERT, COMPAT-01]

requires:
  - phase: 13-json-assert-engine-admin-api
    provides: BodyMatchType.JSON_ASSERT, BodyRule.asserts, BranchDispatchIT seed pattern
  - phase: 11-import-export
    provides: ImportExportRoundTripIT / ImportExportApiTest IMEX harness
provides:
  - JSON_ASSERT + JSON_PATH sibling export→wipe→import→LIVE IT (COMPAT-01 / D-01, D-02, D-06)
  - Unknown bodyRule.type preview HTTP 400 ProblemDetail regression (D-05)
affects:
  - 16-04 closeout verify cmds A–E
  - COMPAT-01 automated IMEX half

tech-stack:
  added: []
  patterns:
    - "IMEX round-trip IT seeds typed MockConfig BodyRule then export REPLACE import GET + mock POST"
    - "Unknown enum bodyRule.type asserted as HTTP 400 ProblemDetail without IMEX_VALIDATION code"

key-files:
  created: []
  modified:
    - src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java
    - src/test/java/com/mockboard/admin/ImportExportApiTest.java

key-decisions:
  - "Keep CURRENT_SCHEMA_VERSION=1; no production IMEX edits (D-01)"
  - "JSON_PATH sibling asserts null after re-import — no forced rewrite (D-02)"
  - "Unknown type fail-loud via Jackson deserialize; do not assert IMEX_VALIDATION code (D-05)"

patterns-established:
  - "COMPAT-01 round-trip: dual-endpoint package through export wipe import admin GET and mock-plane POST"
  - "COMPAT-01 fail-loud: preview MERGE with NOT_A_REAL_TYPE yields 400 and non-null ProblemDetail"

requirements-completed: [COMPAT-01]

coverage:
  - id: D1
    description: "JSON_ASSERT + legacy JSON_PATH survive IMEX export REPLACE wipe import with schemaVersion 1 and LIVE dispatch"
    requirement: COMPAT-01
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java#jsonAssertAndLegacyJsonPathRoundTrip"
        status: pass
      - kind: other
        ref: "build.ps1 -Dit.test=ImportExportRoundTripIT verify (Tests run: 2, Failures: 0)"
        status: pass
    human_judgment: false
  - id: D2
    description: "Unrecognized bodyRule.type NOT_A_REAL_TYPE fails preview with HTTP 400 ProblemDetail"
    requirement: COMPAT-01
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/admin/ImportExportApiTest.java#rejectUnknownBodyMatchType"
        status: pass
      - kind: other
        ref: "build.ps1 -Dtest=ImportExportApiTest#rejectUnknownBodyMatchType test (exit 0)"
        status: pass
    human_judgment: false

duration: 55min
completed: 2026-07-30
status: complete
---

# Phase 16 Plan 01: IMEX JSON_ASSERT Round-Trip + Unknown-Type Fail-Loud Summary

**Automated COMPAT-01 IMEX proof: schemaVersion 1 round-trips JSON_ASSERT with a legacy JSON_PATH sibling, and unknown bodyRule.type fails loud with HTTP 400 ProblemDetail — production IMEX untouched.**

## Performance

- **Duration:** 55 min
- **Started:** 2026-07-30T08:07:48Z
- **Completed:** 2026-07-30T09:02:00Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments

- Extended `ImportExportRoundTripIT` with `jsonAssertAndLegacyJsonPathRoundTrip`: seeds JSON_ASSERT (EXISTS+EQ) + JSON_PATH (`$.legacy`, asserts null), asserts export `schemaVersion == 1`, REPLACE wipe, re-import, admin GET type/asserts preserved, mock POST LIVE hit
- Added `ImportExportApiTest.rejectUnknownBodyMatchType`: preview MERGE with `bodyRule.type=NOT_A_REAL_TYPE` → HTTP 400 + non-null ProblemDetail (no `IMEX_VALIDATION` code assertion)
- Confirmed `ConfigPackageDocument.CURRENT_SCHEMA_VERSION` remains 1; no production IMEX/OpenAPI source edits

## Task Commits

| Task | Commit | Message |
|------|--------|---------|
| 1 | 60c14c5 | test(16-01): JSON_ASSERT + JSON_PATH sibling IMEX round-trip |
| 2 | a38b514 | test(16-01): unknown bodyRule.type fails loud on preview |

## Files Created/Modified

- `src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java` - `jsonAssertAndLegacyJsonPathRoundTrip` export→wipe→import→GET+dispatch (D-06)
- `src/test/java/com/mockboard/admin/ImportExportApiTest.java` - `rejectUnknownBodyMatchType` unknown enum → 400 ProblemDetail (D-05)

## Decisions Made

- Followed D-01/D-02/D-06: inline typed MockConfig builders; no fixture file; JSON_PATH not rewritten
- Followed D-05 Pitfall 3: assert HTTP 400 + non-null body only; do not require `IMEX_VALIDATION` code

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

- PowerShell wrapper reported exit 1 on Mockito stderr during failsafe despite Tests run: 2, Failures: 0 — confirmed green via failsafe-summary

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Wave 1 complete (16-01, 16-02, 16-03); **16-04** verify cmds A–E + COMPAT checkbox closeout unblocked
- Production IMEX unchanged; OpenAPI importer untouched (D-03)

---
*Phase: 16-compatibility-verification-closeout*
*Completed: 2026-07-30*

## Self-Check: PASSED

- FOUND: 16-01-SUMMARY.md
- FOUND: ImportExportRoundTripIT#jsonAssertAndLegacyJsonPathRoundTrip + exportWipeImportMockHit (2 tests green)
- FOUND: ImportExportApiTest#rejectUnknownBodyMatchType (surefire exit 0)
- FOUND commits: 60c14c5, a38b514, docs 599acab
- CURRENT_SCHEMA_VERSION = 1; no production IMEX edits

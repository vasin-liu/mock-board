---
phase: 23-multipart-engine-model
plan: 07
subsystem: testing
tags: [imex, multipart, MultipartFieldOp, schemaVersion, fail-loud, MPART-05]

requires:
  - phase: 23-01
    provides: BodyMatchType.MULTIPART_FIELDS + MultipartFieldOp enums
  - phase: 23-03
    provides: BodyRule.multipartFields wire shape + serde
  - phase: 23-05
    provides: admin BranchConfigValidator multipart checks
provides:
  - "IMEX schemaVersion 1 round-trip for MULTIPART_FIELDS + multipartFields (D-16 / MPART-05)"
  - "Fail-loud unknown MultipartFieldOp on preview + serde (D-16)"
affects: [23-08, phase-24-studio]

tech-stack:
  added: []
  patterns:
    - "Additive schemaVersion 1 IMEX — never bump for multipartFields"
    - "Unknown BodyMatchType / MultipartFieldOp → HTTP 400 ProblemDetail (Jackson enum fail-loud)"

key-files:
  created: []
  modified:
    - src/test/java/com/mockboard/admin/ImportExportApiTest.java
    - src/test/java/com/mockboard/domain/BodyRuleMultipartSerdeTest.java

key-decisions:
  - "Stay schemaVersion 1 additive; no production IMEX copy-path change required (bodyRule already passthrough)"
  - "Unknown multipart op fails at Jackson deserialization — same path as rejectUnknownBodyMatchType"

patterns-established:
  - "ImportExportApiTest mirrors rejectUnknownBodyMatchType for multipartFields[].op"
  - "BodyRuleMultipartSerdeTest asserts InvalidFormatException for NOT_A_REAL_OP"

requirements-completed: [MPART-05]

duration: 75min
completed: 2026-08-09
---

# Phase 23 Plan 07: IMEX MULTIPART_FIELDS round-trip + fail-loud Summary

**schemaVersion 1 IMEX round-trips MULTIPART_FIELDS + multipartFields; unknown type/op fail loud with HTTP 400 (D-16 / MPART-05)**

## Performance

- **Duration:** 75 min
- **Started:** 2026-08-09T09:00:24Z
- **Completed:** 2026-08-09T10:16:00Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments

- Proven additive IMEX: export/import REPLACE retains PRESENT + EQUALS multipart field rules on schemaVersion 1
- Unknown `multipartFields[].op` (`NOT_A_REAL_OP`) preview returns HTTP 400 ProblemDetail — never silent strip
- Companion serde unit fails loud with `InvalidFormatException`; existing `rejectUnknownBodyMatchType` stays green
- Zero production code changes — `ImportExportService` already passes `bodyRule` through

## Task Commits

Each task was committed atomically:

1. **Task 1: IMEX round-trip MULTIPART_FIELDS on schemaVersion 1** - `665638f` (test)
2. **Task 2: Fail-loud unknown MultipartFieldOp** - `cfc3cbe` (test)

**Plan metadata:** see final docs commit below

_Note: TDD RED could not fail — domain + IMEX passthrough already shipped in prior wave plans; tests prove the contract._

## Files Created/Modified

- `src/test/java/com/mockboard/admin/ImportExportApiTest.java` — `multipartFieldsRoundTripSchemaVersion1`, `rejectUnknownMultipartFieldOp`
- `src/test/java/com/mockboard/domain/BodyRuleMultipartSerdeTest.java` — `unknownMultipartFieldOpFailsLoud`

## Decisions Made

- Stay on schemaVersion 1 (D-16 / T-23-16); no schema bump temptation
- Prefer zero main-code change when IMEX already copies `bodyRule` intact
- HTTP preview is the mandatory D-18 item 4 gate; serde unit is companion feedback

## Deviations from Plan

None - plan executed exactly as written.

## TDD Gate Compliance

- Plan `type: execute` with per-task `tdd="true"`; feature already present from Wave 1/2 domain work
- RED phase tests passed immediately (expected: zero main-code change preferred by plan)
- Commits are `test(...)` proving contracts; no separate `feat(...)` needed

## Issues Encountered

- Surefire multi-method `+` filter under PowerShell/`rtk` only ran 1 method once; full-class verify (`ImportExportApiTest,BodyRuleMultipartSerdeTest`) used instead — 23 tests green

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- MPART-05 IMEX half covered; Wave 3 plans 04/06/08 remain for matcher/dispatch/docs
- Fail-loud enum path ready for Studio import UX in Phase 24

## Self-Check: PASSED

- FOUND: ImportExportApiTest.java, BodyRuleMultipartSerdeTest.java, 23-07-SUMMARY.md
- FOUND commits: 665638f, cfc3cbe
- Verify: ImportExportApiTest (17) + BodyRuleMultipartSerdeTest (6) = 23 tests, 0 failures

---
*Phase: 23-multipart-engine-model*
*Completed: 2026-08-09*

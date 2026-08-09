---
phase: 23-multipart-engine-model
plan: 04
subsystem: api
tags: [multipart, BodyMatcher, FailedAssertDetail, NearMissDiagnostics, MULTIPART_FIELDS, Chinese-diagnose, MPART-02, MPART-03, MPART-04]

requires:
  - phase: 23-01
    provides: BodyMatchType.MULTIPART_FIELDS + MultipartFieldRule + MultipartFieldOp wire surface
  - phase: 23-03
    provides: Parts-aware BodySnapshot + overflow reason keys
provides:
  - BodyMatcher multipartFields AND-fold match (PRESENT/EQUALS/CONTAINS/FILENAME_EQUALS)
  - diagnoseMultipartFields Chinese FailedAssertDetail rows (D-12/D-13)
  - NearMissDiagnostics.bodyCost counts MULTIPART_FIELDS failed details (A1)
affects:
  - Phase 24 Studio help op matrix (frozen Chinese + ops)
  - Phase 24/25 near-miss / try-match consume same FailedAssertDetail shape
  - 23-08 MultipartDispatchIT live branch hit path

tech-stack:
  added: []
  patterns:
    - multipartFields AND-fold + first-part-wins; soft-miss on non-multipart/overflow (never CONTAINS on boundary text)
    - FailedAssertDetail.multipartFieldFailure type=MULTIPART_FIELDS; overflow one-row distinct from field-missing

key-files:
  created: []
  modified:
    - src/main/java/com/mockboard/engine/matching/BodyMatcher.java
    - src/main/java/com/mockboard/admin/dto/FailedAssertDetail.java
    - src/main/java/com/mockboard/engine/matching/NearMissDiagnostics.java
    - src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java
    - src/test/java/com/mockboard/engine/matching/NearMissDiagnosticsTest.java

key-decisions:
  - "Overflow Chinese maps PART_COUNT→超过部件数量上限(32), PART_BYTES→部件内容超过字节上限, PARSE_FAILURE→multipart 解析失败 (D-13 freeze)"
  - "bodyCost treats MULTIPART_FIELDS like JSON_ASSERT via failedBody.size() (RESEARCH A1)"
  - "FILENAME_CONTAINS not shipped (D-09 defer to Phase 24)"

patterns-established:
  - "D-09/D-10: PRESENT/EQUALS/CONTAINS/FILENAME_EQUALS; empty multipartFields → false; first matching part name wins"
  - "D-11/D-13: overflow/unavailable emit single MULTIPART_FIELDS detail before field-missing rows"
  - "D-12: per failed field Chinese summary includes field name + op"

requirements-completed: [MPART-02, MPART-03, MPART-04]

duration: 75min
completed: 2026-08-09
---

# Phase 23 Plan 04: BodyMatcher MULTIPART_FIELDS Match + Chinese Diagnose Summary

**Field-name multipart matching with AND-fold ops and Chinese FailedAssertDetail diagnose that feeds NearMissDiagnostics bodyCost (D-09..D-13 / MPART-02/03/04)**

## Performance

- **Duration:** 75 min
- **Started:** 2026-08-09T10:43:11Z
- **Completed:** 2026-08-09T11:58:00Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments

- Implemented `MULTIPART_FIELDS` match: PRESENT / EQUALS / CONTAINS / FILENAME_EQUALS with AND-fold, empty-list miss, first-part-wins
- Soft-miss + distinct Chinese diagnose for overflow keys, non-multipart Content-Type, and null snapshot — never CONTAINS on raw boundary text
- Per-failed-field Chinese `FailedAssertDetail` via `multipartFieldFailure`; `bodyCost` counts detail size like JSON_ASSERT

## Task Commits

Each task was committed atomically:

1. **Task 1: RED — multipart op matrix + Chinese diagnose tests** - `627ec09` (test)
2. **Task 2: GREEN — multipartFields match/diagnose + FailedAssertDetail + bodyCost** - `9cc68b7` (feat)

**Plan metadata:** `47017c1` (docs: complete plan)

_Note: TDD tasks use test → feat commit pair_

## Files Created/Modified

- `src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java` — op matrix + overflow/non-multipart Chinese freeze
- `src/main/java/com/mockboard/engine/matching/BodyMatcher.java` — multipartFields + diagnoseMultipartFields
- `src/main/java/com/mockboard/admin/dto/FailedAssertDetail.java` — multipartFieldFailure factory
- `src/main/java/com/mockboard/engine/matching/NearMissDiagnostics.java` — MULTIPART_FIELDS bodyCost
- `src/test/java/com/mockboard/engine/matching/NearMissDiagnosticsTest.java` — bodyCost ranking regression

## Decisions Made

- Freeze overflow Chinese from RESEARCH Q3 (`超过部件数量上限(32)` / `部件内容超过字节上限` / `multipart 解析失败`) vs field-missing `«缺失»` / wrong-kind `需要文本部件` / `需要文件部件`
- Rank multipart near-miss by failed field count (A1), not flat cost 1
- Leave BranchSelector winner logic untouched; no Studio UI; zero new deps (D-19)

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Matcher ready for 23-08 live MultipartDispatchIT branch hits
- Chinese op matrix frozen for Phase 24 Studio help
- Plans 06 (snapshot honesty) and 08 remain incomplete in phase

## TDD Gate Compliance

- RED commit: `627ec09` test(23-04)
- GREEN commit: `9cc68b7` feat(23-04)
- REFACTOR: not needed

## Self-Check: PASSED

- FOUND: BodyMatcher.java, FailedAssertDetail.java, NearMissDiagnostics.java, BodyMatcherTest.java, NearMissDiagnosticsTest.java, 23-04-SUMMARY.md
- FOUND: commits `627ec09`, `9cc68b7`
- FOUND: MULTIPART_FIELDS / multipartFieldFailure markers; BranchSelector untouched

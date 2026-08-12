---
phase: 23-multipart-engine-model
plan: 08
subsystem: testing
tags: [multipart, RestClient, mock.port, MULTIPART_FIELDS, soft-miss, MPART-02, MPART-04]

requires:
  - phase: 23-02
    provides: Tomcat allowCasualMultipartParsing on mock plane
  - phase: 23-03
    provides: RequestBodyReader Parts path + overflow caps
  - phase: 23-04
    provides: BodyMatcher MULTIPART_FIELDS AND-fold + soft miss
provides:
  - "Live MultipartDispatchIT hit + mismatch on mock.port (D-18 / MPART-02)"
  - "Live over-cap soft miss without HTTP 500 (D-05 / D-18 / MPART-04)"
  - "Null-safe MockDispatchFilter.requestMetrics for multipart BodySnapshot"
affects: [phase-24-studio, phase-25-honesty]

tech-stack:
  added: []
  patterns:
    - "BranchDispatchIT dual-port + RestClient MultiValueMap/ByteArrayResource multipart fixture"
    - "Nested @SpringBootTest lowers mock.matching.multipart-max-parts while Boot servlet max stays 1 MiB"

key-files:
  created:
    - src/test/java/com/mockboard/dispatch/MultipartDispatchIT.java
  modified:
    - src/main/java/com/mockboard/dispatch/MockDispatchFilter.java

key-decisions:
  - "Cap under test is multipart-max-parts=1 via nested DynamicPropertySource; Boot multipart max stays default so container does not 413 first"
  - "requestMetrics must null-check rawBytes — multipart Parts path intentionally leaves rawBytes null"

patterns-established:
  - "MultipartDispatchIT mirrors BranchDispatchIT dual-port; nested OverCapSoftMiss for cap IT"
  - "Live MPART-02/04 proof uses RestClient not MockMvc"

requirements-completed: [MPART-02, MPART-04]

duration: 50min
completed: 2026-08-09
---

# Phase 23 Plan 08: Live MultipartDispatchIT hit + over-cap soft miss Summary

**Live mock.port RestClient IT proves MULTIPART_FIELDS branch hit and part-count over-cap soft miss without HTTP 500 (D-18 / MPART-02/04)**

## Performance

- **Duration:** 50 min
- **Started:** 2026-08-09T12:24:48Z
- **Completed:** 2026-08-09T13:14:31Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments

- Seeded admin endpoint with `MULTIPART_FIELDS` (token EQUALS + file PRESENT); matching multipart POST on mock.port returns branch body
- Mismatched token falls to default branch (same multi-branch contract as BranchDispatchIT)
- Nested IT lowers `mock.matching.multipart-max-parts=1` with 2-part upload → default body, never 500
- Fixed live-path NPE: multipart `BodySnapshot.rawBytes()` is null; `requestMetrics` now null-safe and marks truncated on overflow

## Task Commits

Each task was committed atomically:

1. **Task 1: MultipartDispatchIT field-rule hit** — `a37b250` (test RED) + `e3d4f21` (fix GREEN metrics NPE)
2. **Task 2: Over-cap soft miss** — `cb39710` (test)

**Plan metadata:** `ca6c1ff` (docs: complete live MultipartDispatchIT plan)

_Note: TDD RED failed for real — live multipart hit 500 until requestMetrics null-safety (Rule 1)._

## Files Created/Modified

- `src/test/java/com/mockboard/dispatch/MultipartDispatchIT.java` — dual-port hit/mismatch + nested over-cap soft miss
- `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` — null-safe `requestMetrics` for multipart snapshots

## Decisions Made

- Cap under test is **part count** (`multipart-max-parts=1`), not byte cap — keeps Boot servlet max at 1 MiB so Tomcat does not preempt with 413 (T-23-18)
- RestClient `MultiValueMap` + `ByteArrayResource` filename override is sufficient (no mime4j; casual multipart already on)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Multipart dispatch NPE in requestMetrics**
- **Found during:** Task 1 (live MultipartDispatchIT)
- **Issue:** `BodySnapshot.rawBytes()` is null on Parts path; `requestMetrics` called `.length` → HTTP 500 before branch response
- **Fix:** Null-check `rawBytes`; treat `multipartOverflow` as truncated for metrics
- **Files modified:** `MockDispatchFilter.java`
- **Verification:** `mvn -q "-Dtest=MultipartDispatchIT" test` green (hit + mismatch)
- **Committed in:** `e3d4f21`

---

**Total deviations:** 1 auto-fixed (Rule 1)
**Impact on plan:** Required for live MPART-02/04 correctness; no scope creep.

## Issues Encountered

Live IT surfaced a Wave-3 gap: unit matcher tests never exercised `MockDispatchFilter.requestMetrics` with multipart snapshots.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

Phase 23 engine complete for MPART-02/04 live gates. Studio multipart field rows + try-match evaluate wire remain Phase 24.

## Self-Check: PASSED

- FOUND: `src/test/java/com/mockboard/dispatch/MultipartDispatchIT.java`
- FOUND: `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java`
- FOUND: commits `a37b250`, `e3d4f21`, `cb39710`

---
*Phase: 23-multipart-engine-model*
*Completed: 2026-08-09*

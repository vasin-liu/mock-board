---
phase: 10-extended-faults
plan: 04
subsystem: api
tags: [LIVE-01, DelayScheduler, FAULT-07, AttributionBuilder, call-log, D-13, D-18]

requires:
  - phase: 10-03
    provides: ExtendedFaultExecutor + async gate; status 0/504/200 FaultApplyResult
provides:
  - LIVE-01 IT for faultMode PUT → next-call gateway 504 (D-18)
  - Extended-fault DelayScheduler saturation IT (FAULT-07 / D-13)
  - attributionSummary 扩展故障: prefix for MATCHED/CATCHALL; DELAY_SATURATED unchanged
affects: [10-06-e2e]

tech-stack:
  added: []
  patterns:
    - "summarizeWithExtendedFault only when MATCHED/CATCHALL + faultMode"
    - "Saturation IT: concurrent workers assert ≥1 Rejected (avoid single-probe race)"

key-files:
  created: []
  modified:
    - src/main/java/com/mockboard/logging/AttributionBuilder.java
    - src/main/java/com/mockboard/dispatch/MockDispatchFilter.java
    - src/test/java/com/mockboard/dispatch/ExtendedFaultDispatchIT.java
    - src/test/java/com/mockboard/dispatch/FaultDispatchSaturatedIT.java
    - src/test/java/com/mockboard/logging/AttributionBuilderTest.java

key-decisions:
  - "status 0/504/200 already from ExtendedFaultExecutor — Task 2 only adds summary prefix"
  - "Saturation remains DELAY_SATURATED without 扩展故障: prefix"

patterns-established:
  - "Pattern: AttributionBuilder.extendedFaultPrefix → timeout/close|gateway, connection_reset, malformed:*"
  - "Pattern: concurrent saturation probe reads String body then maps error key (avoid RestClient Map+text/plain)"

requirements-completed: [FAULT-07]

duration: 25min
completed: 2026-07-21
---

# Phase 10 Plan 04: LIVE-01 + saturation + minimal call-log Summary

**LIVE-01 faultMode reload and DelayScheduler saturation proven for extended faults; call-log summaries prefixed with 扩展故障 kinds without Flyway**

## Performance

- **Duration:** 25 min
- **Started:** 2026-07-21T16:40:27Z
- **Completed:** 2026-07-21T17:07:00Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments

- `liveReloadFaultMode` IT: normal 200 → PUT timeout/gateway → next mock call 504 flat JSON (D-18)
- `saturatedExtendedFault` IT: tiny pool + concurrent connection_reset schedules → ≥1× 503 `delay pool saturated` (FAULT-07 / D-13)
- `AttributionBuilder.summarizeWithExtendedFault` + filter wiring; abort paths keep status 0 (no Flyway)

## Task Commits

Each task was committed atomically:

1. **Task 1: RED LIVE-01 and saturation ITs** - `38bae3b` (test)
2. **Task 2: Minimal call-log status/summary** - `f5be85e` (feat)

**Plan metadata:** (this commit)

## Files Created/Modified

- `src/main/java/com/mockboard/logging/AttributionBuilder.java` — extended-fault summary prefixes
- `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` — finalizeLog uses prefix for MATCHED/CATCHALL
- `src/test/java/com/mockboard/dispatch/ExtendedFaultDispatchIT.java` — LIVE-01 faultMode reload
- `src/test/java/com/mockboard/dispatch/FaultDispatchSaturatedIT.java` — extended-fault saturation + concurrent harden
- `src/test/java/com/mockboard/logging/AttributionBuilderTest.java` — prefix unit coverage

## Decisions Made

- Reused existing FaultApplyResult status codes (0 / 504 / 200); no schema migration
- Do not prefix DELAY_SATURATED summaries with 扩展故障:

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Saturation single-probe race / Map converter**
- **Found during:** Task 2 (GREEN verify with both sat tests)
- **Issue:** Probe sometimes received delayed `text/plain` 200; RestClient could not decode Map from text/plain
- **Fix:** Concurrent workers assert ≥1× 503; parse body as String then map error key
- **Files modified:** `FaultDispatchSaturatedIT.java`
- **Verification:** FaultDispatchSaturatedIT 2/2 green with ExtendedFaultDispatchIT
- **Committed in:** `f5be85e` (Task 2)

---

**Total deviations:** 1 auto-fixed (1 bug/flake)
**Impact on plan:** Required for stable FAULT-07 proof; no scope creep.

## Issues Encountered

None beyond the saturation IT race above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Ready for 10-06 (Playwright extended-fault E2E); FAULT-07 closed; Phase 10 incomplete plans: 10-06 only
- No blockers

## Self-Check: PASSED

- [x] key-files.modified exist on disk
- [x] `git log --grep=10-04` shows test + feat commits
- [x] Acceptance: LIVE IT present; sat asserts 503 + flat error; no Flyway; 扩展故障 in filter + AttributionBuilder
- [x] Verification: `mvnw -Dit.test=ExtendedFaultDispatchIT,FaultDispatchSaturatedIT` + AttributionBuilderTest → Tests run: 8 IT + 8 unit, Failures: 0, BUILD SUCCESS

---
*Phase: 10-extended-faults*
*Completed: 2026-07-21*

---
phase: 10-extended-faults
plan: 03
subsystem: api
tags: [ExtendedFaultExecutor, DelayScheduler, FAULT-04, FAULT-05, FAULT-06, FAULT-07, MockDispatchFilter]

requires:
  - phase: 10-01
    provides: faultMode/timeoutStyle/malformedPreset on MatchResult
  - phase: 10-02
    provides: MalformedResponseFactory + TomcatConnectionFaults close vs RST
provides:
  - ExtendedFaultExecutor switches faultMode after DelayScheduler wait
  - MockDispatchFilter async gate delayMs||faultMode with schedule(0) for null delay
  - ExtendedFaultDispatchIT proving gateway/RST/close/malformed (D-08)
affects: [10-04-logs-live, 10-06-e2e]

tech-stack:
  added: []
  patterns:
    - "startAsync before DelayScheduler.schedule to avoid waitMs=0 race"
    - "Malformed Content-Length via setHeader not setContentLength (avoid Tomcat hang)"
    - "Fault path skips template/script; gateway = complete 504 JSON write"

key-files:
  created:
    - src/main/java/com/mockboard/dispatch/ExtendedFaultExecutor.java
    - src/test/java/com/mockboard/dispatch/ExtendedFaultDispatchIT.java
  modified:
    - src/main/java/com/mockboard/dispatch/MockDispatchFilter.java
    - src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java

key-decisions:
  - "startAsync before schedule so faultMode with null delayMs (schedule 0) always has AsyncContext"
  - "Wrong/truncated CL uses response.setHeader(Content-Length) not setContentLength"

patterns-established:
  - "Pattern: needsAsync = delayMs != null || faultMode != null; waitMs = delayMs ?? 0"
  - "Pattern: onFire faultMode → ExtendedFaultExecutor else writeMatchedResponse"

requirements-completed: [FAULT-04, FAULT-05, FAULT-06, FAULT-07]

duration: 55min
completed: 2026-07-21
---

# Phase 10 Plan 03: ExtendedFaultExecutor + async gate Summary

**Extended faults (gateway 504, TCP close≠RST, malformed presets) run on DelayScheduler after startAsync-first wiring; dual-port ExtendedFaultDispatchIT locks FAULT-04/05/06/07**

## Performance

- **Duration:** 55 min
- **Started:** 2026-07-21T07:43:14Z
- **Completed:** 2026-07-21T08:32:00Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments

- `ExtendedFaultExecutor` applies TIMEOUT/GATEWAY|CLOSE, CONNECTION_RESET, MALFORMED (raw body, status 200) without template/script
- `MockDispatchFilter` async gate broadened; `schedule(waitMs)` including 0; saturated 503 path unchanged
- `ExtendedFaultDispatchIT` proves gateway JSON, Connection reset, close≠RST (D-08), invalid_json skips template, wrong CL header vs body

## Task Commits

Each task was committed atomically:

1. **Task 1: RED ExtendedFaultDispatchIT** - `565b483` (test)
2. **Task 2: ExtendedFaultExecutor + filter wiring** - `d1d6d3a` (feat)

**Plan metadata:** (this commit)

## Files Created/Modified

- `src/main/java/com/mockboard/dispatch/ExtendedFaultExecutor.java` — faultMode switch → gateway / close / RST / malformed
- `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` — async gate + onFire fault branch; startAsync-before-schedule
- `src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java` — ExtendedFaultExecutor bean + filter ctor
- `src/test/java/com/mockboard/dispatch/ExtendedFaultDispatchIT.java` — dual-port observable fault ITs

## Decisions Made

- startAsync before `DelayScheduler.schedule` so `waitMs=0` cannot race past unset AsyncContext
- Malformed inflated/truncated Content-Length via `setHeader` to avoid Tomcat blocking on undeclared remaining bytes

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] waitMs=0 raced before AsyncContext**
- **Found during:** Task 2 (GREEN IT hang / no RST)
- **Issue:** Original schedule-then-startAsync left `asyncRef` null when delay was 0, so onFire no-op'd and clients hung
- **Fix:** startAsync first, then schedule; capture AsyncContext in closure
- **Files modified:** `MockDispatchFilter.java`
- **Verification:** ExtendedFaultDispatchIT + FaultDispatchIT green
- **Committed in:** `d1d6d3a` (Task 2)

**2. [Rule 1 - Bug] setContentLength hung on short/wrong CL bodies**
- **Found during:** Task 2 (GREEN IT hang on malformed)
- **Issue:** Servlet container waited for (declared − written) bytes
- **Fix:** `response.setHeader("Content-Length", ...)` instead of `setContentLength`
- **Files modified:** `ExtendedFaultExecutor.java`
- **Verification:** `malformedWrongContentLengthHeaderVsBody` passes
- **Committed in:** `d1d6d3a` (Task 2)

---

**Total deviations:** 2 auto-fixed (2 bugs)
**Impact on plan:** Required for FAULT-05/06 correctness and IT stability; no scope creep.

## Issues Encountered

None beyond the auto-fixed race and Content-Length hang above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Ready for 10-04 (call-log attribution for extended faults) and remaining Phase 10 plans
- FAULT-04/05/06/07 observable on mock plane; FAULT-08 UI already delivered in 10-05

## Self-Check: PASSED

- [x] key-files.created exist on disk
- [x] `git log --grep=10-03` shows test + feat commits
- [x] Acceptance: ExtendedFaultDispatchIT ≥2 faults + D-08; FaultDispatchIT still green
- [x] Verification: `./build.ps1 "-Dfrontend.skip=true" "-Dit.test=ExtendedFaultDispatchIT,FaultDispatchIT" test-compile failsafe:integration-test failsafe:verify` → Tests run: 15, Failures: 0, BUILD SUCCESS

---
*Phase: 10-extended-faults*
*Completed: 2026-07-21*

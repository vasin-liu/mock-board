---
phase: 25-call-log-near-miss
plan: 05
subsystem: testing
tags: [BranchSelector, TryMatchService, NearMissDiagnostics, no-persist, LOGN-02, D-06, D-13]

requires:
  - phase: 25-call-log-near-miss
    provides: RequestLogNearMissService diagnose-from-log (plan 03)
  - phase: 21-panel-near-miss
    provides: BranchSelector golden + NearMissDiagnostics + try-match nearMisses
provides:
  - RequestLogNearMissNoPersistTest entity/Flyway/hot-path freeze
  - Green BranchSelector + TryMatch near-miss + diagnose regression suite
affects:
  - Phase 25 verify / milestone closeout (selector + schema lock-in gates)

tech-stack:
  added: []
  patterns:
    - Filesystem source asserts for RequestLog / Flyway / MockDispatchFilter freeze
    - Surefire gate comment listing regression includes on NoPersist test

key-files:
  created:
    - src/test/java/com/mockboard/admin/RequestLogNearMissNoPersistTest.java
  modified: []

key-decisions:
  - "Path-based freeze over reflection alone — read RequestLog.java + V*__*.sql + MockDispatchFilter.java from project root"
  - "Task 2: no production fixes required — Phase 25 diagnose wiring left winners/ranking untouched"

patterns-established:
  - "LOGN-F01 freeze: fail CI if near_miss / runner_up appear on RequestLog or Flyway"
  - "D-06 freeze: MockDispatchFilter must never mention NearMissDiagnostics"

requirements-completed: [LOGN-02]

duration: 19min
completed: 2026-08-12
---

# Phase 25 Plan 05: BranchSelector / try-match / no-persist regression freeze Summary

**Regression freeze proves diagnose-from-log never changes winners and never writes near-miss columns — BranchSelector + TryMatch near-miss suites green; NoPersist/hot-path asserts lock schema and dispatch**

## Performance

- **Duration:** ~19 min
- **Started:** 2026-08-12T00:54:00Z
- **Completed:** 2026-08-12T01:13:10Z
- **Tasks:** 2
- **Files modified:** 1

## Accomplishments

- Added `RequestLogNearMissNoPersistTest`: RequestLog fields/source, all Flyway `V*__*.sql`, and MockDispatchFilter source freeze
- Full surefire gate green: BranchSelectorTest, TryMatchServiceTest, NearMissDiagnosticsTest, RequestLogNearMissServiceTest, RequestLogNearMissNoPersistTest, SnapshotBodyReconstructorTest
- Confirmed BranchSelector / MockDispatchFilter / NearMissDiagnostics / RequestLog untouched vs HEAD (no semantic creep)

## Task Commits

1. **Task 1: No-persist + hot-path freeze regression test** - `4042fb3` (test)
2. **Task 2: Run BranchSelector + TryMatch near-miss + diagnose regression suite** - verification only (no code change; suite green)

**Plan metadata:** (this commit)

## Files Created/Modified

- `RequestLogNearMissNoPersistTest.java` — entity + Flyway + MockDispatchFilter freeze; documents surefire gate includes

## Decisions Made

- Prefer `Files.readString` from `user.dir` (with parent walk) over classpath-only for `.java` sources
- Snapshot column names remain allowed; forbidden identifiers are `nearMiss` / `near_miss` / `runnerUp` / `runner_up`
- Zero new Maven deps; CallLogs UI (plan 04) not touched

## Deviations from Plan

None - plan executed exactly as written

## Issues Encountered

None

## Verification Results

| Check | Result |
|-------|--------|
| `mvn -q "-Dtest=RequestLogNearMissNoPersistTest" test` | GREEN |
| Full gate `BranchSelectorTest,TryMatchServiceTest,NearMissDiagnosticsTest,RequestLogNearMissServiceTest,RequestLogNearMissNoPersistTest,SnapshotBodyReconstructorTest` | GREEN |
| BranchSelector.java / MockDispatchFilter.java / NearMissDiagnostics / RequestLog.java | untouched (empty git diff) |
| pom.xml | untouched (zero new Maven deps) |

## Next Phase Readiness

- Phase 25 plan 04 (CallLogs UI) remains independent of this freeze; verify-work can rely on these gates
- Ready for remaining Phase 25 plans / phase verification

## Self-Check: PASSED

- RequestLogNearMissNoPersistTest asserts entity, Flyway, MockDispatchFilter
- BranchSelectorTest + TryMatchServiceTest near-miss path remain green
- No production BranchSelector / MockDispatchFilter / NearMissDiagnostics ranking edits
- No Flyway near-miss columns introduced

---
*Phase: 25-call-log-near-miss*
*Completed: 2026-08-12*

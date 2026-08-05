---
phase: 21-panel-near-miss
plan: 03
subsystem: matching
tags: [near-miss, NearMissDiagnostics, NearMissCandidate, D-04, D-05, D-08, tdd]

requires:
  - phase: 21-panel-near-miss
    provides: Query/Header failedRules + BodyMatcher.diagnose (21-01, 21-02)
provides:
  - NearMissCandidate DTO (D-08)
  - TryMatchResponse.nearMisses additive null-safe field
  - NearMissDiagnostics.analyze ranking + K cap (ε=0.001)
affects: [21-04, 21-05]

tech-stack:
  added: []
  patterns:
    - "distance = failedQ+failedH+bodyCost − 0.001*specificity; sort then BRANCH_ORDER; limit K"
    - "Caller passes empty endpoints for live Stage-1 miss; draft/endpoint still scopes diagnose"
    - "distance never fed into BranchSelector (NEAR-04)"

key-files:
  created:
    - src/main/java/com/mockboard/admin/dto/NearMissCandidate.java
    - src/main/java/com/mockboard/engine/matching/NearMissDiagnostics.java
  modified:
    - src/main/java/com/mockboard/admin/dto/TryMatchResponse.java
    - src/main/java/com/mockboard/admin/TryMatchService.java
    - src/test/java/com/mockboard/admin/TryMatchServiceTest.java
    - src/test/java/com/mockboard/engine/matching/NearMissDiagnosticsTest.java

key-decisions:
  - "ε=0.001 public constant; JSON_ASSERT bodyCost = failed detail count; other types cost 1"
  - "branchName resolved from optional draft MockConfig responses by id"
  - "BranchSelector.java untouched"

patterns-established:
  - "Near-miss is a projection of matcher diagnose helpers — not a second engine"

requirements-completed: [NEAR-01, NEAR-04]

coverage:
  - id: D1
    description: NearMissCandidate + TryMatchResponse.nearMisses null-safe additive field
    requirement: NEAR-01
    verification:
      - kind: unit
        ref: mvn -q "-Dtest=TryMatchServiceTest,TryMatchApiTest" test
        status: pass
    human_judgment: false
  - id: D2
    description: analyze ranks by D-05 distance, caps at K, excludes winner
    requirement: NEAR-01
    verification:
      - kind: unit
        ref: mvn -q "-Dtest=NearMissDiagnosticsTest,BranchSelectorTest" test
        status: pass
    human_judgment: false
  - id: D3
    description: Boolean winner golden unchanged by analyze (NEAR-04)
    requirement: NEAR-04
    verification:
      - kind: unit
        ref: NearMissDiagnosticsTest#booleanWinnerGolden_flippingOneFailingAssertMakesThatBranchWin_nearMissDoesNotAlter
        status: pass
    human_judgment: false

duration: 45min
completed: 2026-08-05
status: complete
---

# Phase 21 Plan 03: NearMissDiagnostics Ranking Summary

**NearMissCandidate / TryMatchResponse.nearMisses shipped; NearMissDiagnostics.analyze ranks enabled non-default non-winners by failed-rule distance − ε specificity then BRANCH_ORDER, capped at K, without touching BranchSelector.**

## Performance

- **Duration:** ~45 min
- **Started:** 2026-08-05T06:18:00Z
- **Completed:** 2026-08-05T07:10:00Z
- **Tasks:** 2
- **Files modified:** 6

## Accomplishments

- `NearMissCandidate` D-08 shape with immutable list copies
- `TryMatchResponse.nearMisses` additive; compact null → `List.of()`
- `NearMissDiagnostics.analyze` — filter, diagnose via failedRules/diagnose, distance, sort, limit K
- Enabled NearMissDiagnosticsTest (K-cap, ranking, winner exclusion, draft name, NEAR-04 golden)

## Task Commits

1. **Task 1: NearMissCandidate + nearMisses** - `2950286` (feat)
2. **Task 2 RED: ranking suite** - `5761cf8` (test)
3. **Task 2 GREEN: NearMissDiagnostics.analyze** - `a64af9b` (feat)

## Files Created/Modified

- `NearMissCandidate.java` — DTO
- `NearMissDiagnostics.java` — analyze + EPSILON
- `TryMatchResponse.java` / `TryMatchService.java` / tests — empty nearMisses until 21-04
- `NearMissDiagnosticsTest.java` — enabled suite

## Decisions Made

- Live Stage-1 miss emptiness is caller policy (empty endpoints list)
- EQ assert golden uses JSON-encoded values (`"\"silver\""`) matching BodyMatcher.evalEq

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3] Golden EQ values unquoted**
- **Issue:** RED golden used `EQ "silver"`; evalEq requires JSON `"\"silver\""`
- **Fix:** Quote assert values in NearMissDiagnosticsTest
- **Verification:** NearMissDiagnosticsTest + BranchSelectorTest green

---

**Total deviations:** 1 auto-fixed
**Impact:** Test-only; no production semantic change

## Issues Encountered

- Parallel executor stalled after Task 1; Task 2 finished in orchestrator

## Known Stubs

TryMatchService still passes empty nearMisses — wire in 21-04. Panel UI in 21-05.

## User Setup Required

None.

## Next Phase Readiness

- Diagnostics ready for TryMatchService.evaluate wire (21-04)

## Self-Check: PASSED

- FOUND: NearMissDiagnostics.analyze + EPSILON
- FOUND: commits 2950286, 5761cf8, a64af9b
- FOUND: BranchSelector.java unmodified

---
*Phase: 21-panel-near-miss*
*Completed: 2026-08-05*

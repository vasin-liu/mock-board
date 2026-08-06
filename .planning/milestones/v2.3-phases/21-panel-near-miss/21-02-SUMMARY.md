---
phase: 21-panel-near-miss
plan: 02
subsystem: matching
tags: [near-miss, diagnoseJsonAssert, FailedAssertDetail, BodyMatcher, D-06, D-07, tdd]

requires:
  - phase: 21-panel-near-miss
    provides: Wave 0 BodyMatcher diagnose stubs + FailedAssertDetail sketch (21-00)
provides:
  - FailedAssertDetail structured DTO (assert + bodyTypeFailure factories)
  - BodyMatcher.diagnoseJsonAssert sharing evalOne (D-06) with OR best-group (D-07)
  - BodyMatcher.diagnose uniform entry for all BodyMatchType
affects: [21-03, 21-04]

tech-stack:
  added: []
  patterns:
    - "diagnoseJsonAssert reuses evalOne — no parallel JsonPath switch (D-06)"
    - "assertGroups: fewest-failure group; 组间或 / 组内且 in summary (D-07)"
    - "Non-assert failures → FailedAssertDetail.bodyTypeFailure(type, summary), groupIndex=-1"

key-files:
  created:
    - src/main/java/com/mockboard/admin/dto/FailedAssertDetail.java
  modified:
    - src/main/java/com/mockboard/engine/matching/BodyMatcher.java
    - src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java

key-decisions:
  - "OR diagnose reports only best (fewest-failure) group; empty diagnose when any group fully passes"
  - "BodyMatcher.diagnose delegates JSON_ASSERT to diagnoseJsonAssert; other types soft-miss without throw"
  - "BranchSelector.java untouched — matches() boolean path unchanged (NEAR-04)"

patterns-established:
  - "Uniform failedBody object shape for all body rule types (RESEARCH discretion)"
  - "Chinese OR vocabulary in server summary strings — React only renders"

requirements-completed: [NEAR-02, NEAR-04]

coverage:
  - id: D1
    description: diagnoseJsonAssert returns FailedAssertDetail via shared evalOne; flat + OR best-group parity
    requirement: NEAR-02
    verification:
      - kind: unit
        ref: mvn -q "-Dtest=BodyMatcherTest,BranchSelectorTest" test
        status: pass
    human_judgment: false
  - id: D2
    description: OR assertGroups summaries include 组间或 and 组内且 (D-07)
    requirement: NEAR-02
    verification:
      - kind: unit
        ref: BodyMatcherTest#diagnoseJsonAssert_orGroupSummariesIncludeChineseZuNeiAndZuJianVocabulary
        status: pass
    human_judgment: false
  - id: D3
    description: Non-assert body failures return uniform type+summary objects; success empty
    requirement: NEAR-02
    verification:
      - kind: unit
        ref: BodyMatcherTest#diagnose_nonAssertFailure_returnsUniformTypeAndSummary
        status: pass
    human_judgment: false
  - id: D4
    description: matches() / BranchSelector winner path unchanged
    requirement: NEAR-04
    verification:
      - kind: unit
        ref: mvn -q "-Dtest=BranchSelectorTest" test
        status: pass
    human_judgment: false

duration: 70min
completed: 2026-08-05
status: complete
---

# Phase 21 Plan 02: BodyMatcher diagnoseJsonAssert Summary

**BodyMatcher diagnose helpers share evalOne with jsonAssert and emit structured FailedAssertDetail (including OR-group Chinese summaries and uniform non-assert type+summary objects) without changing live matches() semantics.**

## Performance

- **Duration:** ~70 min
- **Started:** 2026-08-05T05:00:00Z
- **Completed:** 2026-08-05T05:50:00Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments

- `FailedAssertDetail` record with assertFailure / bodyTypeFailure factories
- `diagnoseJsonAssert` — flat asserts + OR best-group; 组间或 / 组内且 summaries; soft empty on parse errors
- `diagnose` — JSON_ASSERT delegates; other BodyMatchType failures return one uniform object; never throws
- BodyMatcherTest parity enabled; BranchSelector untouched / green

## Task Commits

1. **Task 1 RED: diagnoseJsonAssert tests** - `efb938f` (test)
2. **Task 1 GREEN: diagnoseJsonAssert + FailedAssertDetail** - `4fc4efa` (feat)
3. **Task 2 RED: body diagnose non-assert tests** - `05e680f` (test)
4. **Task 2 GREEN: BodyMatcher.diagnose** - `9c3e69a` (feat)

**Plan metadata:** `c5241f4` / `4f59d2d` (docs: complete plan)

## Files Created/Modified

- `src/main/java/com/mockboard/admin/dto/FailedAssertDetail.java` — structured DTO
- `src/main/java/com/mockboard/engine/matching/BodyMatcher.java` — diagnoseJsonAssert + diagnose
- `src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java` — parity + non-assert suite

## Decisions Made

- Best OR group = fewest failures; fully matching group → empty diagnose
- Non-assert summaries are Chinese/readable type phrases via `summarizeBodyMiss`
- Zero new Maven deps (D-10)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Duplicate diagnose overloads during parallel GREEN**
- **Found during:** Task 2 GREEN (concurrent agent + orchestrator edits)
- **Issue:** Stub `UnsupportedOperationException` diagnose coexisted with a second 3-arg diagnose → compile failure / UOE at runtime
- **Fix:** Single 3-arg + 4-arg pair; 4-arg uses matches(..., compiledRegex) + summarizeBodyMiss soft-catch
- **Verification:** `BodyMatcherTest,BranchSelectorTest` green

**2. [Rule 3 - Blocking] Restored Wave 0 Query/Header tests during local mvn runs**
- **Found during:** Task 1 RED verification
- **Issue:** Parallel 21-01 WIP enabled `failedRules` tests before production methods landed, breaking `testCompile`
- **Fix:** Local `git checkout HEAD -- QueryMatcherTest/HeaderMatcherTest` before Maven only — not committed; 21-01 completed separately
- **Verification:** BodyMatcherTest + BranchSelectorTest BUILD SUCCESS

---

**Total deviations:** 2 auto-fixed (blocking)
**Impact on plan:** No scope creep; BranchSelector still untouched; QueryMatcher/HeaderMatcher production code not edited by this plan

## Issues Encountered

- Parallel Wave 1 agents briefly raced on BodyMatcher.java (imports/multi-catch earlier; duplicate diagnose later)

## Known Stubs

None for this plan. NearMissDiagnostics / TryMatchService.nearMisses / TryMatchPanel owned by 21-03..21-05.

## User Setup Required

None.

## Next Phase Readiness

- Query/Header failedRules + Body diagnose ready for NearMissDiagnostics (21-03)
- No BranchSelector semantic change

## Self-Check: PASSED

- FOUND: diagnoseJsonAssert + diagnose in BodyMatcher.java
- FOUND: FailedAssertDetail.java with groupIndex
- FOUND: commits efb938f, 4fc4efa, 05e680f, 9c3e69a
- FOUND: BranchSelector.java unmodified

---
*Phase: 21-panel-near-miss*
*Completed: 2026-08-05*

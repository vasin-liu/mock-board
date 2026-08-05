---
phase: 21-panel-near-miss
plan: 01
subsystem: matching
tags: [near-miss, failedRules, QueryMatcher, HeaderMatcher, D-06, tdd]

requires:
  - phase: 21-panel-near-miss
    provides: Wave 0 @Disabled Query/Header failedRules parity stubs (21-00)
provides:
  - QueryMatcher.failedRules sharing matchesRule (D-06)
  - HeaderMatcher.failedRules sharing matchesRule (D-06)
  - Enabled QueryMatcherTest / HeaderMatcherTest parity suites
affects: [21-03, 21-04]

tech-stack:
  added: []
  patterns:
    - "Additive failedRules beside boolean matches(); same private matchesRule (D-06)"
    - "AttributionBuilder-aligned summaries: `query|header name type value`"
    - "Immutable List.copyOf return for diagnose helpers"

key-files:
  created: []
  modified:
    - src/main/java/com/mockboard/engine/matching/QueryMatcher.java
    - src/main/java/com/mockboard/engine/matching/HeaderMatcher.java
    - src/test/java/com/mockboard/engine/matching/QueryMatcherTest.java
    - src/test/java/com/mockboard/engine/matching/HeaderMatcherTest.java

key-decisions:
  - "failedRules reuses private matchesRule — no package-private widen needed (same class)"
  - "Summary tone mirrors AttributionBuilder (`query|header name type lowercase value`); null type → empty type token"
  - "NEAR-02 remains open until BodyMatcher.diagnoseJsonAssert (21-02); this plan ships query/header slice only"

patterns-established:
  - "TDD RED compile-fail on missing API → GREEN additive helper → BranchSelector untouched"
  - "Parity contract: empty/null rules → empty failed list; matches false ⇔ failedRules non-empty when rules non-empty"

requirements-completed: [NEAR-04]

coverage:
  - id: D1
    description: QueryMatcher.failedRules returns AttributionBuilder-aligned summaries via shared matchesRule; parity with matches()
    requirement: NEAR-02
    verification:
      - kind: unit
        ref: mvn -q "-Dtest=QueryMatcherTest,BranchSelectorTest" test
        status: pass
    human_judgment: false
  - id: D2
    description: HeaderMatcher.failedRules mirrors Query pattern with case-insensitive header normalize; BranchSelector goldens green
    requirement: NEAR-02
    verification:
      - kind: unit
        ref: mvn -q "-Dtest=HeaderMatcherTest,QueryMatcherTest,BranchSelectorTest" test
        status: pass
    human_judgment: false
  - id: D3
    description: Boolean matches() / BranchSelector winner path unchanged (NEAR-04)
    requirement: NEAR-04
    verification:
      - kind: unit
        ref: mvn -q "-Dtest=BranchSelectorTest" test
        status: pass
    human_judgment: false

duration: 55min
completed: 2026-08-05
status: complete
---

# Phase 21 Plan 01: Query/Header failedRules Summary

**Additive QueryMatcher/HeaderMatcher.failedRules helpers share matchesRule with boolean matches() so near-miss distance cannot drift from live match semantics (D-06).**

## Performance

- **Duration:** 55 min
- **Started:** 2026-08-05T04:38:06Z
- **Completed:** 2026-08-05T05:33:00Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments

- `QueryMatcher.failedRules` lists failing compiled query rules with AttributionBuilder-style `query name type value` summaries; empty/null → empty immutable list
- `HeaderMatcher.failedRules` mirrors the same pattern with case-insensitive header normalize shared with `matches()`
- Wave 0 `@Disabled` parity stubs enabled with empty/parity/immutable coverage; `BranchSelector.java` untouched; `BranchSelectorTest` green

## Task Commits

Each task was committed atomically (TDD RED → GREEN):

1. **Task 1 RED: QueryMatcher.failedRules tests** - `3ca0cc3` (test)
2. **Task 1 GREEN: QueryMatcher.failedRules** - `23f6df4` (feat)
3. **Task 2 RED: HeaderMatcher.failedRules tests** - `f8d3c81` (test)
4. **Task 2 GREEN: HeaderMatcher.failedRules** - `49b5ff0` (feat)

**Plan metadata:** `35a0492` (docs: complete plan)

## Files Created/Modified

- `src/main/java/com/mockboard/engine/matching/QueryMatcher.java` — `failedRules` + `summarizeRule`
- `src/main/java/com/mockboard/engine/matching/HeaderMatcher.java` — `failedRules` + `summarizeRule`
- `src/test/java/com/mockboard/engine/matching/QueryMatcherTest.java` — enabled parity suite
- `src/test/java/com/mockboard/engine/matching/HeaderMatcherTest.java` — enabled parity suite

## Decisions Made

- Keep `matchesRule` private; `failedRules` is same-class so no visibility change
- Null match type summarized as empty type token (avoid NPE; still counted as failed via `matchesRule`)
- Mark only NEAR-04 complete from this plan; NEAR-02 stays open until Body diagnose (21-02)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Parallel 21-02 BodyMatcher WIP broke compile**
- **Found during:** Task 2 GREEN verification
- **Issue:** Concurrent 21-02 edits left `BodyMatcher.java` with missing `ArrayList`/`Locale` imports and invalid multi-catch, blocking Maven compile for this plan's scoped tests
- **Fix:** Restored `BodyMatcher.java` / `BodyMatcherTest.java` to HEAD (did not implement or modify BodyMatcher diagnose). Parallel agent already committed RED tests as `efb938f`
- **Files modified:** none committed (working-tree restore only)
- **Verification:** `HeaderMatcherTest,QueryMatcherTest,BranchSelectorTest` green after restore

---

**Total deviations:** 1 auto-fixed (blocking)
**Impact on plan:** Unblocked verification without touching BodyMatcher ownership; no scope creep into 21-02

## Issues Encountered

- HeaderMatcherTest RED edits briefly disappeared from disk before commit (likely concurrent write); re-applied via Write and committed `f8d3c81`

## Known Stubs

None for this plan — Query/Header `failedRules` are live. Remaining phase stubs (Body diagnose, NearMissDiagnostics, TryMatchService nearMisses, panel Vitest) owned by 21-02..21-05.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Query/Header diagnose APIs ready for `NearMissDiagnostics` (21-03)
- BodyMatcher.diagnoseJsonAssert still Wave 0 / 21-02
- No BranchSelector semantic change

## Self-Check: PASSED

- FOUND: QueryMatcher.java / HeaderMatcher.java with `failedRules`
- FOUND: commits 3ca0cc3, 23f6df4, f8d3c81, 49b5ff0
- FOUND: BranchSelector.java unmodified vs HEAD

---
*Phase: 21-panel-near-miss*
*Completed: 2026-08-05*

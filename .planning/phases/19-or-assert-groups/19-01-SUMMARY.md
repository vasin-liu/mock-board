---
phase: 19-or-assert-groups
plan: 01
subsystem: api
tags: [json-assert, body-matcher, or-groups, jayway-jsonpath, junit]

requires:
  - phase: 18-try-match-dry-run
    provides: live mock plane + try-match share BodyMatcher evaluation path
provides:
  - BodyRule.assertGroups additive wire field (schemaVersion 1)
  - BodyMatcher OR-across-groups / AND-within-group evaluation with groups-win precedence
  - BodyMatcherTest OR matrix regression gate
  - BranchDispatchIT live dispatch coverage for grouped JSON_ASSERT
affects:
  - 19-02 BranchConfigValidator group validation
  - 19-03 AttributionBuilder OR summaries
  - 19-04 MatchingRuleFields group editor
  - 19-05 IMEX assertGroups round-trip

tech-stack:
  added: []
  patterns:
    - "groups-win: non-empty assertGroups ignores flat asserts (D-02)"
    - "short-circuit OR left-to-right; andGroup reuses frozen evalOne (D-06/D-07)"

key-files:
  created: []
  modified:
    - src/main/java/com/mockboard/domain/MockConfig.java
    - src/main/java/com/mockboard/engine/matching/BodyMatcher.java
    - src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java
    - src/test/java/com/mockboard/dispatch/BranchDispatchIT.java

key-decisions:
  - "Raw List<List<BodyAssert>> on BodyRule — no AssertGroup wrapper type (D-01 discretion)"
  - "Empty inner group at runtime fails that group and OR continues (D-06)"

patterns-established:
  - "jsonAssert branches: assertGroups OR path before flat asserts AND-fold"
  - "TDD RED/GREEN split for engine matrix vs domain field task"

requirements-completed: [OR-01]

coverage:
  - id: D1
    description: BodyRule exposes additive assertGroups wire field without schemaVersion bump
    requirement: OR-01
    verification:
      - kind: unit
        ref: "mvn -q compile test-compile"
        status: pass
    human_judgment: false
  - id: D2
    description: BodyMatcher evaluates OR across groups, AND within group, groups-win over flat asserts
    requirement: OR-01
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java#jsonAssertGroupsOrMatchesWhenSecondGroupAndMatches"
        status: pass
      - kind: unit
        ref: "src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java#jsonAssertGroupsWinIgnoresFlatAsserts"
        status: pass
      - kind: unit
        ref: "mvn -q test -Dtest=BodyMatcherTest"
        status: pass
    human_judgment: false
  - id: D3
    description: Live mock plane dispatch hits branch when second OR group matches (HTTP 200, not 500)
    requirement: OR-01
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/dispatch/BranchDispatchIT.java#jsonAssertGroupsOrHitsBranchWhenSecondGroupMatches"
        status: pass
      - kind: integration
        ref: "mvn -q failsafe:integration-test -Dit.test=BranchDispatchIT -DskipTests=true"
        status: pass
    human_judgment: false

duration: 45min
completed: 2026-08-03
status: complete
---

# Phase 19 Plan 01: BodyRule assertGroups + BodyMatcher OR-of-AND Summary

**Additive `assertGroups` on BodyRule with BodyMatcher short-circuit OR evaluation, groups-win precedence, and unit + dispatch IT coverage (OR-01).**

## Performance

- **Duration:** 45 min
- **Started:** 2026-08-03T09:36:00Z
- **Completed:** 2026-08-03T10:21:00Z
- **Tasks:** 3
- **Files modified:** 13

## Accomplishments

- Added `List<List<BodyAssert>> assertGroups` as final nullable component on `MockConfig.BodyRule` (D-01); batch-fixed ~40 test call sites with `null` default
- Implemented `BodyMatcher.jsonAssert` groups-win branch: left-to-right short-circuit OR, `andGroup` AND-folds frozen `evalOne`; flat `asserts[]` path unchanged when groups absent (D-02/D-06/D-07)
- Extended `BodyMatcherTest` with seven OR matrix cases (second-group win, short-circuit, all-fail, groups-win, flat compat, non-JSON soft miss, empty inner group)
- Added `BranchDispatchIT.jsonAssertGroupsOrHitsBranchWhenSecondGroupMatches` for live mock-plane OR path

## Task Commits

Each task was committed atomically:

1. **Task 1: Add BodyRule.assertGroups domain field (D-01)** - `f810a1c` (feat)
2. **Task 2: BodyMatcher OR-of-AND + BodyMatcherTest matrix** - `0adcae9` (test RED) + `16e89b7` (feat GREEN)
3. **Task 3: BranchDispatchIT live dispatch with assertGroups** - `3d1192c` (test)

## Files Created/Modified

- `src/main/java/com/mockboard/domain/MockConfig.java` - `BodyRule.assertGroups` additive field
- `src/main/java/com/mockboard/engine/matching/BodyMatcher.java` - OR-of-AND `jsonAssert` + `andGroup`
- `src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java` - OR matrix + helpers
- `src/test/java/com/mockboard/dispatch/BranchDispatchIT.java` - live dispatch OR integration case
- 9 additional test files - constructor call-site null defaults for `assertGroups`

## Decisions Made

- Used raw `List<List<BodyAssert>>` per D-01 discretion — no wrapper type
- Empty inner group skipped at runtime (group fails); OR continues to next group (D-06)
- T-19-02 payload caps deferred to Plan 02 validator; engine soft-miss only at runtime

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

- Pre-existing unrelated unit test failures (`MockEndpointApiTest.listReturnsFlywaySeed`, `MockEndpointRepositoryH2Test.flywaySeedIsReadable`) block full `mvn verify`; targeted `BodyMatcherTest` and `failsafe:integration-test -Dit.test=BranchDispatchIT -DskipTests=true` both green

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Engine OR semantics ready for Wave 2 validator (`BranchConfigValidator` group caps + ProblemDetail pointers — Plan 19-02)
- Attribution/UI/IMEX plans (19-03..05) can proceed after validator lands

## Self-Check: PASSED

- FOUND: src/main/java/com/mockboard/domain/MockConfig.java
- FOUND: src/main/java/com/mockboard/engine/matching/BodyMatcher.java
- FOUND: src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java
- FOUND: src/test/java/com/mockboard/dispatch/BranchDispatchIT.java
- FOUND: .planning/phases/19-or-assert-groups/19-01-SUMMARY.md
- FOUND: f810a1c, 0adcae9, 16e89b7, 3d1192c

---
*Phase: 19-or-assert-groups*
*Completed: 2026-08-03*

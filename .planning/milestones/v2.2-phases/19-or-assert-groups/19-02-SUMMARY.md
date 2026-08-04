---
phase: 19-or-assert-groups
plan: 02
subsystem: api
tags: [json-assert, validation, problem-detail, assert-groups, junit]

requires:
  - phase: 19-or-assert-groups
    plan: 01
    provides: BodyRule.assertGroups wire field + BodyMatcher groups-win precedence
provides:
  - BranchConfigValidator assertGroups caps (8 groups / 32 total rows)
  - groupsWin helper mirroring engine D-02 precedence
  - Nested ProblemDetail paths assertGroups[g][i].field (D-05)
  - BranchConfigValidatorTest + ImportValidationExceptionHandlerTest regression gates
affects:
  - 19-03 AttributionBuilder OR summaries
  - 19-04 MatchingRuleFields group editor
  - 19-05 IMEX assertGroups round-trip (validator reuse)

tech-stack:
  added: []
  patterns:
    - "groupsWin(bodyRule): assertGroups non-empty ignores flat asserts at save time"
    - "validateAssertRow shared between flat asserts[i] and assertGroups[g][i] paths"

key-files:
  created: []
  modified:
    - src/main/java/com/mockboard/admin/BranchConfigValidator.java
    - src/test/java/com/mockboard/admin/BranchConfigValidatorTest.java
    - src/test/java/com/mockboard/admin/ImportValidationExceptionHandlerTest.java

key-decisions:
  - "groupsWin static helper on BodyRule — prevents validator/engine precedence drift (Pitfall 4)"
  - "Empty inner group error at assertGroups list path; row errors at assertGroups[g][i].field"

patterns-established:
  - "Save-time JSON_ASSERT: groups path exclusive when assertGroups non-empty; flat path unchanged otherwise"

requirements-completed: [OR-02]

coverage:
  - id: D1
    description: BranchConfigValidator enforces groups-win, 8 group cap, 32 total row cap, empty inner group reject
    requirement: OR-02
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/admin/BranchConfigValidatorTest.java#groupsWinIgnoresInvalidFlatAsserts"
        status: pass
      - kind: unit
        ref: "src/test/java/com/mockboard/admin/BranchConfigValidatorTest.java#moreThan8GroupsRejected"
        status: pass
      - kind: unit
        ref: "mvn -q test -Dtest=BranchConfigValidatorTest"
        status: pass
    human_judgment: false
  - id: D2
    description: ProblemDetail errors[].path uses assertGroups[g][i].field nested pointers (D-05)
    requirement: OR-02
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/admin/BranchConfigValidatorTest.java#groupedBlankPathUsesNestedPointerGolden"
        status: pass
      - kind: unit
        ref: "src/test/java/com/mockboard/admin/ImportValidationExceptionHandlerTest.java#mapsAssertValidationNestedAssertGroupsPathInProblemDetail"
        status: pass
      - kind: unit
        ref: "mvn -q test -Dtest=BranchConfigValidatorTest,ImportValidationExceptionHandlerTest"
        status: pass
    human_judgment: false

duration: 25min
completed: 2026-08-03
status: complete
---

# Phase 19 Plan 02: BranchConfigValidator Group Caps + ProblemDetail Pointers Summary

**Save-time assertGroups validation with groups-win precedence, 8/32 caps, and nested assertGroups[g][i].field ProblemDetail pointers (OR-02).**

## Performance

- **Duration:** 25 min
- **Started:** 2026-08-03T10:34:00Z
- **Completed:** 2026-08-03T10:59:00Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments

- Extended `BranchConfigValidator.validateJsonAssert` with `groupsWin` branch: non-empty `assertGroups` validates exclusively; flat `asserts` path unchanged when groups absent (D-02)
- Added `MAX_ASSERT_GROUPS = 8`; total assert rows capped at `MAX_ASSERTS = 32` across all groups; empty inner groups rejected fail-loud (D-04)
- Refactored shared `validateAssertRow` for flat `asserts[i]` and nested `assertGroups[g][i]` paths; per-row rules reuse `validateAssertValue`
- Golden tests prove `responses[0].bodyRule.assertGroups[1][0].path` (and `.op`/`.value`) pointers; handler test confirms ProblemDetail JSON serialization (D-05)

## Task Commits

Each task was committed atomically:

1. **Task 1: validateJsonAssert groups-win branch + caps** - `971954f` (test RED) + `23a01c8` (feat GREEN)
2. **Task 2: Nested ProblemDetail pointer golden + handler serialization** - `b8f0c7b` (test)

## Files Created/Modified

- `src/main/java/com/mockboard/admin/BranchConfigValidator.java` — groupsWin, validateAssertGroups, validateFlatAsserts, MAX_ASSERT_GROUPS
- `src/test/java/com/mockboard/admin/BranchConfigValidatorTest.java` — groups-win, caps, empty-group, nested pointer goldens
- `src/test/java/com/mockboard/admin/ImportValidationExceptionHandlerTest.java` — nested assertGroups path in ProblemDetail

## Decisions Made

- `groupsWin(BodyRule)` static helper shared pattern with BodyMatcher — single precedence check (Pitfall 4 mitigation)
- Empty inner group errors use list-level `assertGroups` path; per-row field violations use `assertGroups[g][i].field`

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Validator gate ready for Wave 3 (AttributionBuilder OR summaries — 19-03) and Wave 4 UI (19-04)
- IMEX import inherits validator rules when 19-05 lands

## Self-Check: PASSED

- FOUND: src/main/java/com/mockboard/admin/BranchConfigValidator.java
- FOUND: src/test/java/com/mockboard/admin/BranchConfigValidatorTest.java
- FOUND: src/test/java/com/mockboard/admin/ImportValidationExceptionHandlerTest.java
- FOUND: .planning/phases/19-or-assert-groups/19-02-SUMMARY.md
- FOUND: 971954f, 23a01c8, b8f0c7b

---
*Phase: 19-or-assert-groups*
*Completed: 2026-08-03*

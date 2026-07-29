---
phase: 13-json-assert-engine-admin-api
plan: 03
subsystem: api
tags: [json-assert, validation, problem-detail, admin-api, tdd]

requires:
  - phase: 13-01
    provides: BodyMatchType.JSON_ASSERT, BodyAssert, JsonAssertOp domain types
provides:
  - CODE_ASSERT_VALIDATION on ImportValidationException
  - BranchConfigValidator JSON_ASSERT save-time validation with indexed errors[]
  - ASSERT-02 ProblemDetail pointer contract for Phase 14 UI
affects:
  - 13-04 attribution and dispatch ITs
  - Phase 14 MatchingRuleFields assert error binding

tech-stack:
  added: []
  patterns:
    - "Reuse ImportValidationException + GlobalExceptionHandler for assert field errors (no new exception type)"
    - "Accumulate all assert ErrorEntry paths under responses[i].bodyRule.asserts[j].*"

key-files:
  created:
    - src/test/java/com/mockboard/admin/BranchConfigValidatorTest.java
  modified:
    - src/main/java/com/mockboard/admin/BranchConfigValidator.java
    - src/main/java/com/mockboard/admin/ImportValidationException.java
    - src/test/java/com/mockboard/admin/ImportValidationExceptionHandlerTest.java

key-decisions:
  - "Reuse ImportValidationException.CODE_ASSERT_VALIDATION instead of AssertValidationException"
  - "Ignore BodyRule.value when type is JSON_ASSERT"
  - "Cap asserts list at 32; REGEX value max length 512"

patterns-established:
  - "Assert validation throws ImportValidationException with indexed path pointers for Phase 14 binding"
  - "Non-assert branch invariants remain IllegalArgumentException"

requirements-completed: [ASSERT-02]

coverage:
  - id: D1
    description: "Admin save rejects empty/null asserts, blank path, null op, missing EQ/CONTAINS/REGEX value, invalid EQ JSON, REGEX>512 with ASSERT_VALIDATION errors[]"
    requirement: ASSERT-02
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/admin/BranchConfigValidatorTest.java
        status: pass
    human_judgment: false
  - id: D2
    description: "GlobalExceptionHandler maps CODE_ASSERT_VALIDATION to ProblemDetail code + errors[].path"
    requirement: ASSERT-02
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/admin/ImportValidationExceptionHandlerTest.java#mapsAssertValidationCodeWithIndexedErrorsPath
        status: pass
    human_judgment: false

duration: 40min
completed: 2026-07-29
status: complete
---

# Phase 13 Plan 03: Admin JSON_ASSERT Validation Summary

**Admin create/update rejects bad `JSON_ASSERT` asserts with RFC 7807 `ASSERT_VALIDATION` and `responses[i].bodyRule.asserts[j].*` field pointers (ASSERT-02 / D-10..D-12).**

## Performance

- **Duration:** 40 min
- **Started:** 2026-07-29T13:01:02Z
- **Completed:** 2026-07-29T13:41:00Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments

- Save-time `JSON_ASSERT` validation in `BranchConfigValidator` (empty asserts, path/op/value, EQ JSON parse, REGEX ≤512, asserts ≤32)
- `ImportValidationException.CODE_ASSERT_VALIDATION` reuses existing ProblemDetail `errors[]` handler path
- Unit coverage locks indexed pointer contract for Phase 14 UI binding

## Task Commits

1. **Task 1: RED — BranchConfigValidatorTest + ASSERT_VALIDATION handler case** - `b87b829` (test)
2. **Task 2: GREEN — validate JSON_ASSERT via ImportValidationException** - `dee70b0` (feat)

**Plan metadata:** `c9cab7a` (docs: complete plan)

## Files Created/Modified

- `src/test/java/com/mockboard/admin/BranchConfigValidatorTest.java` — ASSERT-02 unit matrix
- `src/test/java/com/mockboard/admin/ImportValidationExceptionHandlerTest.java` — ASSERT_VALIDATION ProblemDetail case
- `src/main/java/com/mockboard/admin/BranchConfigValidator.java` — JSON_ASSERT validation + ObjectMapper injection
- `src/main/java/com/mockboard/admin/ImportValidationException.java` — `CODE_ASSERT_VALIDATION`

## Decisions Made

- Reused `ImportValidationException` with `CODE_ASSERT_VALIDATION` (minimal handler churn; D-11 discretion)
- Ignored `BodyRule.value` when type is `JSON_ASSERT` (do not require clients to omit)
- Optional asserts list size cap of 32 applied (T-13-07 / RESEARCH)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Parallel 13-02 BodyMatcher multi-catch compile error**
- **Found during:** Task 2 GREEN verify
- **Issue:** `BodyMatcher.jsonAssert` multi-catch listed `PatternSyntaxException | IllegalArgumentException` (subclass relationship — compile failure blocked our surefire run)
- **Fix:** Catch only `IllegalArgumentException` (covers `PatternSyntaxException`); parallel wave already had/aligned the same fix — **not included in 13-03 task commits**
- **Files modified:** `BodyMatcher.java` (local working-tree only / sibling wave)
- **Verification:** `./mvnw -t toolchains.xml -q -Dtest=BranchConfigValidatorTest,ImportValidationExceptionHandlerTest test` exit 0
- **Committed in:** N/A (out of 13-03 scope; left for 13-02)

## TDD Gate Compliance

- RED commit: `b87b829` — `test(13-03): add failing test for JSON_ASSERT admin validation`
- GREEN commit: `dee70b0` — `feat(13-03): implement JSON_ASSERT admin validation`
- No REFACTOR commit required

## Known Stubs

None.

## Threat Flags

None beyond plan threat model (T-13-06 REGEX length, T-13-07 asserts cap mitigated in validator).

## Self-Check: PASSED

- FOUND: `src/main/java/com/mockboard/admin/BranchConfigValidator.java`
- FOUND: `src/main/java/com/mockboard/admin/ImportValidationException.java` (`CODE_ASSERT_VALIDATION`)
- FOUND: `src/test/java/com/mockboard/admin/BranchConfigValidatorTest.java`
- FOUND: `src/test/java/com/mockboard/admin/ImportValidationExceptionHandlerTest.java`
- FOUND: commit `b87b829`
- FOUND: commit `dee70b0`

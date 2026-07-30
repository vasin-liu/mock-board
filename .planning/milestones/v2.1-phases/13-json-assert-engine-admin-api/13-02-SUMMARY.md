---
phase: 13-json-assert-engine-admin-api
plan: 02
subsystem: api
tags: [jayway-jsonpath, jackson, body-matching, json-assert, soft-miss]

requires:
  - phase: 13-01
    provides: "JsonAssertOp, BodyMatchType.JSON_ASSERT, BodyRule.asserts, BodyAssert"
provides:
  - "BodyMatcher.jsonAssert AND fold over EXISTS|NOT_EXISTS|EMPTY|NOT_EMPTY|EQ|CONTAINS|REGEX"
  - "Soft miss (false, no throw) for non-JSON / bad path / empty asserts / type mismatch / bad REGEX"
  - "BodyMatcherTest authoritative op matrix for Phase 14 help (D-05)"
affects:
  - 13-03 BranchConfigValidator assert validation
  - 13-04 AttributionBuilder + BranchDispatchIT
  - Phase 14 matching help copy alignment

tech-stack:
  added: []
  patterns:
    - "jsonAssert broad catch (JacksonException|JsonPathException|IllegalArgumentException) → false; legacy jsonPath catch unchanged"
    - "EQ via ObjectMapper.valueToTree(pathResult).equals(readTree(expected JSON text))"
    - "Assert REGEX uses Pattern.find(); whole-body REGEX stays matches()"

key-files:
  created: []
  modified:
    - src/main/java/com/mockboard/engine/matching/BodyMatcher.java
    - src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java

key-decisions:
  - "Fail-fast objectMapper.readTree(body) before assert loop for non-JSON soft miss"
  - "NOT_EMPTY treats Number/Boolean non-null as match; EMPTY only String/Collection/Map"
  - "CONTAINS on non-String/non-Collection soft-misses; array elements try JSON-parse then string"
  - "Do not widen legacy jsonPath catch set (Open Question 1)"

patterns-established:
  - "BodyMatcherTest helpers: assertRule / exists / eq / contains for matrix readability"
  - "jsonPathLegacyEmptyNullMissingStillMiss locks EXISTS vs JSON_PATH semantic split"

requirements-completed: [ASSERT-01, ASSERT-03]

coverage:
  - id: D1
    description: "Multi-row JSON_ASSERT AND-fold across operator matrix (EXISTS..REGEX)"
    requirement: ASSERT-01
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java#jsonAssertAndRequiresAllRows
        status: pass
    human_judgment: false
  - id: D2
    description: "EQ tree equality; quoted string 42 ≠ number 42"
    requirement: ASSERT-01
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java#jsonAssertEqUsesJsonNodeEqualsAndRejectsStringVsNumber
        status: pass
    human_judgment: false
  - id: D3
    description: "REGEX uses find (partial), not full matches"
    requirement: ASSERT-01
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java#jsonAssertRegexUsesFindNotFullMatches
        status: pass
    human_judgment: false
  - id: D4
    description: "Soft miss on non-JSON, empty asserts, invalid path, CONTAINS on object — no throw"
    requirement: ASSERT-03
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java#jsonAssertSoftMissNonJsonBodyEmptyAssertsInvalidPathAndContainsOnObject
        status: pass
    human_judgment: false
  - id: D5
    description: "Legacy JSON_PATH empty/null/missing miss unchanged; EXISTS still true for empty object"
    requirement: ASSERT-01
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java#jsonPathLegacyEmptyNullMissingStillMiss
        status: pass
    human_judgment: false

duration: 35min
completed: 2026-07-29
status: complete
---

# Phase 13 Plan 02: BodyMatcher JSON_ASSERT op matrix + soft miss Summary

**`BodyMatcher.jsonAssert` evaluates AND-folded path+op asserts with locked D-05 semantics and soft-miss (never 500) for hostile/non-JSON inputs.**

## Performance

- **Duration:** 35 min
- **Started:** 2026-07-29T13:01:03Z
- **Completed:** 2026-07-29T13:36:00Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments

- Extended `BodyMatcherTest` with full op matrix + soft-miss + legacy JSON_PATH regression (ASSERT-01/03, D-04..D-09)
- Implemented `jsonAssert` AND fold with EXISTS / NOT_EXISTS / EMPTY / NOT_EMPTY / EQ / CONTAINS / REGEX
- Soft catch returns false for Jackson/JsonPath/IllegalArgument (incl. PatternSyntaxException); `jsonPath()` body unchanged (D-06)

## Task Commits

Each task was committed atomically:

1. **Task 1: RED — BodyMatcherTest op matrix** - `dcc9c4e` (test)
2. **Task 2: GREEN — jsonAssert AND fold + soft catch** - `2cc153d` (feat)

**Plan metadata:** `5f9f374` (docs: complete plan)

_Note: TDD tasks use test → feat commit pair_

## Files Created/Modified

- `src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java` — authoritative op matrix + soft miss
- `src/main/java/com/mockboard/engine/matching/BodyMatcher.java` — `jsonAssert` / `evalOne` / per-op evaluators

## Decisions Made

- Fail-fast `readTree` on body before assert loop to soft-miss non-JSON early
- EQ uses `valueToTree` bridge for Jayway Map/List results (A3)
- Legacy `jsonPath` catch set left as `PathNotFoundException` only (Open Question 1)
- ScriptSandboxIT / RequestLogIT working-tree diffs are unrelated WIP (no BodyRule ctors) — left unstaged

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Multi-catch subclass conflict**
- **Found during:** Task 2 (GREEN compile)
- **Issue:** `PatternSyntaxException` is a subclass of `IllegalArgumentException` — illegal multi-catch pair
- **Fix:** Catch `IllegalArgumentException` only (covers PatternSyntaxException for T-13-03)
- **Files modified:** `BodyMatcher.java`
- **Verification:** `BodyMatcherTest` exit 0
- **Committed in:** feat(13-02) Task 2

---

**Total deviations:** 1 auto-fixed (Rule 1)
**Impact on plan:** Compile fix only; soft-miss mitigation for REGEX still covered.

## Issues Encountered

- PowerShell does not support bash heredoc for `git commit`; used PowerShell here-string instead
- ScriptSandboxIT / RequestLogIT had pre-existing unrelated WIP; no BodyRule ctor fallout to fix

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Op matrix locked for Phase 14 help copy
- Ready for 13-03 `BranchConfigValidator` + ProblemDetail `ASSERT_VALIDATION`
- Ready for 13-04 attribution + BranchDispatchIT

## TDD Gate Compliance

- RED: `dcc9c4e` test(13-02) — 9 matrix failures confirmed before implementation
- GREEN: `2cc153d` feat(13-02) — `./mvnw -t toolchains.xml -q -Dtest=BodyMatcherTest test` exit 0

## Self-Check: PASSED

- FOUND: `src/main/java/com/mockboard/engine/matching/BodyMatcher.java` (`jsonAssert`)
- FOUND: `src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java` (op matrix)
- FOUND: commits `dcc9c4e`, `2cc153d`

---
*Phase: 13-json-assert-engine-admin-api*
*Completed: 2026-07-29*

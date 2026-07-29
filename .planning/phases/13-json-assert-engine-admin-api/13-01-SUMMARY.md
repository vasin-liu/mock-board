---
phase: 13-json-assert-engine-admin-api
plan: 01
subsystem: api
tags: [jackson, body-matching, json-assert, serde, domain]

requires: []
provides:
  - "JsonAssertOp enum (EXISTS|NOT_EXISTS|EMPTY|NOT_EMPTY|EQ|CONTAINS|REGEX)"
  - "BodyMatchType.JSON_ASSERT"
  - "MockConfig.BodyAssert + BodyRule.asserts 4th component"
  - "BodyRuleJsonAssertSerdeTest (ASSERT-04 legacy JSON_PATH + JSON_ASSERT round-trip)"
affects:
  - 13-02 BodyMatcher jsonAssert op matrix
  - 13-03 BranchConfigValidator assert validation
  - 13-04 AttributionBuilder + BranchDispatchIT

tech-stack:
  added: []
  patterns:
    - "Additive JSON document field on BodyRule (no Flyway) — missing asserts → null"
    - "Exhaustive BodyMatchType switch: JSON_ASSERT temporary false until plan 02"

key-files:
  created:
    - src/main/java/com/mockboard/engine/matching/JsonAssertOp.java
    - src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java
  modified:
    - src/main/java/com/mockboard/engine/matching/BodyMatchType.java
    - src/main/java/com/mockboard/domain/MockConfig.java
    - src/main/java/com/mockboard/engine/matching/BodyMatcher.java
    - src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java
    - src/test/java/com/mockboard/logging/AttributionBuilderTest.java
    - src/test/java/com/mockboard/dispatch/BranchDispatchIT.java
    - src/test/java/com/mockboard/engine/matching/BranchScorerTest.java
    - src/test/java/com/mockboard/engine/routing/RoutingTableTest.java
    - src/test/java/com/mockboard/engine/script/ScriptRequestContextTest.java

key-decisions:
  - "BodyMatcher JSON_ASSERT arm returns false until plan 13-02 (safe soft miss; no UnsupportedOperationException)"
  - "AttributionBuilder left unchanged — generic type+value summary until plan 13-04"
  - "No Flyway; asserts is additive JSON column field only (D-14)"

patterns-established:
  - "BodyRule 4-arg constructors pass null asserts for non-JSON_ASSERT rules"
  - "EQ wire value encoded as JSON text fragment (e.g. \"\\\"u1\\\"\") in serde fixtures"

requirements-completed: [ASSERT-04]

coverage:
  - id: D1
    description: "JSON_ASSERT BodyRule with asserts[] round-trips via Jackson 3 ObjectMapper"
    requirement: ASSERT-04
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java#jsonAssertRoundTripsWithTwoAsserts
        status: pass
    human_judgment: false
  - id: D2
    description: "Legacy three-field JSON_PATH JSON deserializes with asserts null and value preserved"
    requirement: ASSERT-04
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java#legacyJsonPathDeserializesWithAssertsNull
        status: pass
    human_judgment: false
  - id: D3
    description: "JsonAssertOp exposes EXISTS NOT_EXISTS EMPTY NOT_EMPTY EQ CONTAINS REGEX"
    requirement: ASSERT-04
    verification:
      - kind: unit
        ref: src/main/java/com/mockboard/engine/matching/JsonAssertOp.java
        status: pass
    human_judgment: false

duration: 51min
completed: 2026-07-29
status: complete
---

# Phase 13 Plan 01: JSON_ASSERT domain types + serde Summary

**Jackson-serdeable `JSON_ASSERT` BodyRule surface (`JsonAssertOp`, `BodyAssert`, optional `asserts`) with legacy `JSON_PATH` rows loading as `asserts == null` — no Flyway.**

## Performance

- **Duration:** 51 min
- **Started:** 2026-07-29T12:02:57Z
- **Completed:** 2026-07-29T12:54:00Z
- **Tasks:** 2
- **Files modified:** 11

## Accomplishments

- Added `JsonAssertOp` and `BodyMatchType.JSON_ASSERT` (D-03)
- Extended `MockConfig.BodyRule` with `List<BodyAssert> asserts`; nested `BodyAssert(path, op, value)` (D-01)
- Green `BodyRuleJsonAssertSerdeTest` for JSON_ASSERT round-trip and legacy JSON_PATH asserts-null (ASSERT-04 / D-02 / D-14)
- Updated all `new MockConfig.BodyRule(...)` call sites with 4th arg `null`; `BodyMatcher` placeholder `JSON_ASSERT → false`

## Task Commits

Each task was committed atomically:

1. **Task 1: RED — BodyRuleJsonAssertSerdeTest** - `df8ed40` (test)
2. **Task 2: GREEN — JsonAssertOp, JSON_ASSERT, BodyAssert, ctor fallout** - `fe85ad7` (feat)

**Plan metadata:** `f8af624` (docs: complete plan)

_Note: TDD tasks use test → feat commit pair_

## Files Created/Modified

- `src/main/java/com/mockboard/engine/matching/JsonAssertOp.java` — assert operator enum
- `src/main/java/com/mockboard/engine/matching/BodyMatchType.java` — `JSON_ASSERT`
- `src/main/java/com/mockboard/domain/MockConfig.java` — `BodyAssert` + `BodyRule.asserts`
- `src/main/java/com/mockboard/engine/matching/BodyMatcher.java` — exhaustive switch placeholder
- `src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java` — ASSERT-04 serde
- Test ctor fallout: `BodyMatcherTest`, `AttributionBuilderTest`, `BranchDispatchIT`, `BranchScorerTest`, `RoutingTableTest`, `ScriptRequestContextTest`

## Decisions Made

- Temporary `BodyMatcher` `JSON_ASSERT → false` until plan 02 (plan-allowed soft miss; avoids incomplete switch compile error)
- Left `AttributionBuilder.summarizeBodyRule` generic until plan 04 (no switch on type today)
- No schema migration (D-14)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Restored UTF-8 after PowerShell Set-Content corruption**
- **Found during:** Task 2 (ctor fallout bulk edit)
- **Issue:** `Set-Content` rewrote `AttributionBuilderTest` / `BranchDispatchIT` and broke Chinese string literals (unmappable UTF-8)
- **Fix:** `git checkout` restored files; re-applied `, null` via StrReplace (UTF-8 safe)
- **Files modified:** AttributionBuilderTest, BranchDispatchIT, ScriptRequestContextTest, RoutingTableTest, BranchScorerTest
- **Verification:** `BodyRuleJsonAssertSerdeTest` + related unit tests green
- **Committed in:** `fe85ad7` (Task 2)

---

**Total deviations:** 1 auto-fixed (Rule 1)
**Impact on plan:** Encoding fix only; no scope change. Domain/serde delivered as planned.

## Issues Encountered

- PowerShell bulk-edit path corrupted UTF-8 — switched to StrReplace for Chinese-containing sources

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Domain wire shape ready for plan 13-02 (`BodyMatcher.jsonAssert` + op matrix)
- Admin validation (13-03) and attribution/IT (13-04) can consume `BodyAssert` / `JSON_ASSERT`

## TDD Gate Compliance

- RED: `df8ed40` test(13-01) — compile failure confirmed before domain types
- GREEN: `fe85ad7` feat(13-01) — `BodyRuleJsonAssertSerdeTest` exit 0

## Self-Check: PASSED

- FOUND: `src/main/java/com/mockboard/engine/matching/JsonAssertOp.java`
- FOUND: `src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java`
- FOUND: `MockConfig.BodyAssert` / `BodyRule.asserts`
- FOUND: commits `df8ed40`, `fe85ad7`
- No Flyway migration files added

---
*Phase: 13-json-assert-engine-admin-api*
*Completed: 2026-07-29*

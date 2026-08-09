---
phase: 23-multipart-engine-model
plan: 01
subsystem: api
tags: [multipart, BodyRule, Jackson, MultipartFieldOp, MULTIPART_FIELDS, serde, MPART-05]

requires:
  - phase: 13-json-assert-engine-admin-api
    provides: Additive BodyRule asserts/assertGroups pattern + BodyRuleJsonAssertSerdeTest analog
provides:
  - BodyMatchType.MULTIPART_FIELDS wire type (IMEX-locked name)
  - MultipartFieldOp PRESENT|EQUALS|CONTAINS|FILENAME_EQUALS (D-09; no REGEX/FILENAME_CONTAINS)
  - MockConfig.MultipartFieldRule + BodyRule.multipartFields additive field
  - BodyRuleMultipartSerdeTest green (round-trip + legacy null multipartFields)
affects:
  - 23-02 Tomcat casual multipart + yml caps
  - 23-03 RequestBodyReader Parts path
  - 23-04 BodyMatcher multipart match + Chinese diagnose
  - 23-05 BranchConfigValidator + AttributionBuilder
  - 23-07 IMEX round-trip

tech-stack:
  added: []
  patterns:
    - Additive BodyRule JSON column field (no Flyway) with null legacy deserialization
    - Temporary BodyMatcher soft-miss stub for new enum until matcher plan

key-files:
  created:
    - src/main/java/com/mockboard/engine/matching/MultipartFieldOp.java
    - src/test/java/com/mockboard/domain/BodyRuleMultipartSerdeTest.java
  modified:
    - src/main/java/com/mockboard/engine/matching/BodyMatchType.java
    - src/main/java/com/mockboard/domain/MockConfig.java
    - src/main/java/com/mockboard/engine/matching/BodyMatcher.java
    - src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java
    - src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java
    - src/test/java/com/mockboard/logging/AttributionBuilderTest.java
    - src/test/java/com/mockboard/dispatch/BranchDispatchIT.java
    - src/test/java/com/mockboard/engine/matching/BranchScorerTest.java
    - src/test/java/com/mockboard/engine/routing/RoutingTableTest.java
    - src/test/java/com/mockboard/engine/script/ScriptRequestContextTest.java
    - src/test/java/com/mockboard/admin/BranchConfigValidatorTest.java
    - src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java
    - src/test/java/com/mockboard/engine/matching/NearMissDiagnosticsTest.java
    - src/test/java/com/mockboard/engine/routing/EndpointIndexerTest.java

key-decisions:
  - "Deferred FILENAME_CONTAINS to Phase 24 (D-09 discretion)"
  - "BodyMatcher MULTIPART_FIELDS temporarily returns false / Chinese placeholder until plan 04"
  - "AttributionBuilder unchanged — default summarizeBodyRule path sufficient until plan 05"

patterns-established:
  - "BodyRule 6-component record: (type, value, semanticMode, asserts, assertGroups, multipartFields)"
  - "Serde tests mirror BodyRuleJsonAssertSerdeTest for additive wire fields"

requirements-completed: [MPART-05]

duration: 28min
completed: 2026-08-09
---

# Phase 23 Plan 01: MULTIPART_FIELDS Domain Wire + Jackson Serde Summary

**Additive `MULTIPART_FIELDS` BodyRule surface with `MultipartFieldOp` and Jackson round-trip that keeps legacy body rules loadable (`multipartFields` null)**

## Performance

- **Duration:** 28 min
- **Started:** 2026-08-09T04:33:04Z
- **Completed:** 2026-08-09T05:01:00Z
- **Tasks:** 2
- **Files modified:** 16

## Accomplishments

- Locked IMEX wire name `MULTIPART_FIELDS` and ops PRESENT/EQUALS/CONTAINS/FILENAME_EQUALS (D-07/D-09)
- Extended `BodyRule` with `multipartFields` without Flyway; legacy JSON deserializes with null list (D-16)
- Green `BodyRuleMultipartSerdeTest` + intact `BodyRuleJsonAssertSerdeTest`; project compiles with 6-arg BodyRule

## Task Commits

Each task was committed atomically:

1. **Task 1: RED — BodyRuleMultipartSerdeTest** - `58c2a9e` (test)
2. **Task 2: GREEN — MultipartFieldOp + BodyRule + ctor fallout** - `55666a1` (feat)

**Plan metadata:** `1676443` (docs: complete plan)

_Note: TDD RED → GREEN gate commits present_

## Files Created/Modified

- `MultipartFieldOp.java` — D-09 operators (no FILENAME_CONTAINS/REGEX)
- `BodyMatchType.java` — `MULTIPART_FIELDS`
- `MockConfig.java` — `MultipartFieldRule` + `BodyRule.multipartFields`
- `BodyMatcher.java` — exhaustive switch stub (soft-miss / Chinese placeholder)
- `BodyRuleMultipartSerdeTest.java` — MPART-05 serde foundation
- Test/IT ctor fallout files — pass `null` 6th arg for non-multipart rules

## Decisions Made

- FILENAME_CONTAINS deferred to Phase 24 (plan discretion aligned with CONTEXT)
- Real multipart match/diagnose deferred to plan 04; Attribution summary to plan 05
- `AttributionBuilder.java` listed in plan but not modified — non-exhaustive if/return already handles new types via default format until plan 05 adds dedicated summary

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Extra BodyRule ctor sites beyond plan file list**
- **Found during:** Task 2 (GREEN compile)
- **Issue:** `NearMissDiagnosticsTest` and `EndpointIndexerTest` also construct `BodyRule` with 5 args
- **Fix:** Appended `null` multipartFields argument
- **Files modified:** `NearMissDiagnosticsTest.java`, `EndpointIndexerTest.java`
- **Verification:** `mvn -DskipTests compile test-compile` exit 0
- **Committed in:** `55666a1`

**Total deviations:** 1 auto-fixed (Rule 3)
**Impact on plan:** Necessary compile fallout only; no scope creep into matcher/validator behavior.

## Issues Encountered

None

## TDD Gate Compliance

- RED commit present: `58c2a9e` (`test(23-01): ...`) — compile failure confirmed before GREEN
- GREEN commit present: `55666a1` (`feat(23-01): ...`) — serde tests green after
- No REFACTOR commit required

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Domain wire ready for plan 02 (Tomcat casual multipart + yml caps) and plan 03 (Parts reader)
- Matcher/validator/IMEX plans can consume `MULTIPART_FIELDS` + `multipartFields` without schema migration

## Self-Check: PASSED

- FOUND: MultipartFieldOp.java, BodyMatchType.java, MockConfig.java, BodyRuleMultipartSerdeTest.java, 23-01-SUMMARY.md
- FOUND commits: `58c2a9e` (RED), `55666a1` (GREEN)
- Serde verify: `BodyRuleMultipartSerdeTest` + `BodyRuleJsonAssertSerdeTest` green
- No Flyway migrations added; MultipartFieldOp has no FILENAME_CONTAINS/REGEX

---
*Phase: 23-multipart-engine-model*
*Completed: 2026-08-09*

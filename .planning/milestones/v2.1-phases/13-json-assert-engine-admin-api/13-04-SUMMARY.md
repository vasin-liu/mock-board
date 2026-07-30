---
phase: 13-json-assert-engine-admin-api
plan: 04
subsystem: api
tags: [json-assert, attribution, branch-dispatch, failsafe, tdd]

requires:
  - phase: 13-02
    provides: BodyMatcher.jsonAssert AND fold + soft miss
  - phase: 13-03
    provides: BranchConfigValidator ASSERT_VALIDATION + admin save of JSON_ASSERT
provides:
  - AttributionBuilder.summarizeBodyRule JSON_ASSERT arm (D-13)
  - BranchDispatchIT live EXISTS+EQ, EMPTY, soft-miss cases (ASSERT-01/03)
  - Phase 13 backend success criteria 1–4 observable beyond unit tests
affects:
  - Phase 14 MatchingRuleFields UI / help / legacy convert
  - Phase 16 IMEX docs + full suite closeout

tech-stack:
  added: []
  patterns:
    - "D-13 attribution: body json_assert {path} {OP} && ...; empty asserts → body json_assert"
    - "Live JSON_ASSERT IT: admin create four-arg BodyRule → mock-plane RestClient POST"
    - "Failsafe on JDK 8 host: build.ps1 + -Dskip.installnodenpm -Dskip.npm -Dsurefire.skip"

key-files:
  created: []
  modified:
    - src/main/java/com/mockboard/logging/AttributionBuilder.java
    - src/test/java/com/mockboard/logging/AttributionBuilderTest.java
    - src/test/java/com/mockboard/dispatch/BranchDispatchIT.java

key-decisions:
  - "Skip miss-level assert index in attribution (D-13 discretion)"
  - "Verify IT via build.ps1 (JAVA_HOME=21); -Dfrontend.skip unused in pom — use skip.installnodenpm/skip.npm"

patterns-established:
  - "AttributionBuilderTest locks exact D-13 summary string including JSON_PATH regression"
  - "BranchDispatchIT jsonAssert* trio covers hit, miss-to-default, and ASSERT-03 soft miss"

requirements-completed: [ASSERT-01, ASSERT-02, ASSERT-03, ASSERT-04]

coverage:
  - id: D1
    description: "Call-log body attribution for JSON_ASSERT is path+op joined by && (D-13)"
    requirement: ASSERT-01
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/logging/AttributionBuilderTest.java#jsonAssertBodyRuleSummarizesPathAndOpPairs
        status: pass
    human_judgment: false
  - id: D2
    description: "Live mock plane hits EXISTS+EQ JSON_ASSERT branch; EQ miss falls to default"
    requirement: ASSERT-01
    verification:
      - kind: integration
        ref: src/test/java/com/mockboard/dispatch/BranchDispatchIT.java#jsonAssertExistsAndEqHitsBranch
        status: pass
    human_judgment: false
  - id: D3
    description: "Live EMPTY assert selects branch when path holds empty array"
    requirement: ASSERT-01
    verification:
      - kind: integration
        ref: src/test/java/com/mockboard/dispatch/BranchDispatchIT.java#jsonAssertEmptyHitsBranch
        status: pass
    human_judgment: false
  - id: D4
    description: "Malformed JSON against JSON_ASSERT soft-misses to default; no HTTP 500"
    requirement: ASSERT-03
    verification:
      - kind: integration
        ref: src/test/java/com/mockboard/dispatch/BranchDispatchIT.java#jsonAssertMalformedBodySoftMissNo500
        status: pass
    human_judgment: false
  - id: D5
    description: "Admin save of JSON_ASSERT config works end-to-end in IT (ASSERT-02 live path)"
    requirement: ASSERT-02
    verification:
      - kind: integration
        ref: src/test/java/com/mockboard/dispatch/BranchDispatchIT.java#jsonAssertExistsAndEqHitsBranch
        status: pass
    human_judgment: false
  - id: D6
    description: "Legacy JSON_PATH template fixture still works; no Flyway (ASSERT-04)"
    requirement: ASSERT-04
    verification:
      - kind: integration
        ref: src/test/java/com/mockboard/dispatch/BranchDispatchIT.java#templateBodyJsonPathEcho
        status: pass
    human_judgment: false

duration: 70min
completed: 2026-07-29
status: complete
---

# Phase 13 Plan 04: Attribution summary + JSON_ASSERT BranchDispatchIT Summary

**Call-log D-13 `body json_assert …` summaries plus ≥2 live BranchDispatchIT cases (EXISTS+EQ, EMPTY, soft-miss) close Phase 13 backend success criteria.**

## Performance

- **Duration:** 70 min
- **Started:** 2026-07-29T13:49:46Z
- **Completed:** 2026-07-29T15:05:00Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments

- `AttributionBuilder.summarizeBodyRule` emits `body json_assert $.items EMPTY && $.id EQ` (D-13); null/empty asserts → `body json_assert`
- `BranchDispatchIT` proves admin-created JSON_ASSERT configs hit on mock plane (EXISTS+EQ, EMPTY) and soft-miss malformed bodies without 500
- Quick unit set + failsafe `BranchDispatchIT` green; no UI / Flyway changes

## Task Commits

Each task was committed atomically:

1. **Task 1 RED: AttributionBuilderTest JSON_ASSERT summary** - `00649b4` (test)
2. **Task 1 GREEN: summarizeBodyRule JSON_ASSERT arm** - `3fbf89e` (feat)
3. **Task 2: BranchDispatchIT JSON_ASSERT live cases** - `9f9dca6` (test)

**Plan metadata:** (pending docs commit)

_Note: Task 2 is IT-only against prior-wave engine/validator — single test commit._

## Files Created/Modified

- `src/main/java/com/mockboard/logging/AttributionBuilder.java` — JSON_ASSERT summarizeBodyRule arm
- `src/test/java/com/mockboard/logging/AttributionBuilderTest.java` — D-13 + empty-fallback + JSON_PATH lock
- `src/test/java/com/mockboard/dispatch/BranchDispatchIT.java` — jsonAssertExistsAndEqHitsBranch, jsonAssertEmptyHitsBranch, jsonAssertMalformedBodySoftMissNo500

## Decisions Made

- Miss-level assert index attribution skipped (D-13 non-blocker)
- Verify used `./build.ps1` (JAVA_HOME=JDK 21) with `-Dskip.installnodenpm=true -Dskip.npm=true -Dsurefire.skip=true -Dit.test=BranchDispatchIT verify` because pom has no `frontend.skip` and host Maven JVM is JDK 8

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Failsafe verify needs JDK 21 Maven JVM + npm skip**
- **Found during:** Task 2 verify
- **Issue:** `./mvnw -Dfrontend.skip=true verify` fails: (a) `frontend.skip` not wired in pom; (b) frontend-maven-plugin needs class file 61 while Maven runs on JDK 8
- **Fix:** Use `./build.ps1` + `-Dskip.installnodenpm=true -Dskip.npm=true`; add `-Dsurefire.skip=true` so verify does not re-run unrelated surefire failures before failsafe
- **Files modified:** none (invocation only)
- **Verification:** `IT_EXIT=0` for BranchDispatchIT
- **Committed in:** N/A (runtime invocation)

---

**Total deviations:** 1 auto-fixed (Rule 3)
**Impact on plan:** Same failsafe coverage; documents correct Windows/JDK 8 host invocation.

## Issues Encountered

- PowerShell splits unquoted `-Dkey=value` / comma `-Dtest=a,b` — always quote Maven `-D` props
- ScriptSandboxIT / RequestLogIT unrelated WIP left unstaged (per orchestrator note)

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 13 backend ASSERT-01..04 complete
- Ready for Phase 14 MatchingRuleFields UI / help / JSON_PATH convert
- Attribution summary string is the call-log contract Phase 14 can display

## TDD Gate Compliance

- RED: `00649b4` test(13-04) — AttributionBuilderTest 2 failures confirmed (`body json_assert null`)
- GREEN: `3fbf89e` feat(13-04) — AttributionBuilderTest exit 0
- Task 2: IT-only commit `9f9dca6` (implementation already in 13-02/13-03)

## Known Stubs

None.

## Threat Flags

None beyond plan threat model (T-13-11 accept — summary is path+op only).

## Self-Check: PASSED

- FOUND: `src/main/java/com/mockboard/logging/AttributionBuilder.java` (`json_assert`)
- FOUND: `src/test/java/com/mockboard/logging/AttributionBuilderTest.java`
- FOUND: `src/test/java/com/mockboard/dispatch/BranchDispatchIT.java` (`JSON_ASSERT`)
- FOUND: commit `00649b4`
- FOUND: commit `3fbf89e`
- FOUND: commit `9f9dca6`

---
*Phase: 13-json-assert-engine-admin-api*
*Completed: 2026-07-29*

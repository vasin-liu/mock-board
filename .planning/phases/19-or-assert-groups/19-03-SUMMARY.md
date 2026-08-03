---
phase: 19-or-assert-groups
plan: 03
subsystem: api
tags: [json-assert, attribution, assert-groups, logging, junit]

requires:
  - phase: 19-or-assert-groups
    plan: 01
    provides: BodyRule.assertGroups wire field + BodyMatcher groups-win precedence
  - phase: 19-or-assert-groups
    plan: 02
    provides: BranchConfigValidator assertGroups validation
provides:
  - AttributionBuilder.summarizeBodyRule OR group joiners (&& within, || between)
  - groups-win summary precedence mirroring engine D-02
  - AttributionBuilderTest golden || summary + D-09 build() wiring regression
affects:
  - 19-04 MatchingRuleFields group editor (matchSummaries alignment)
  - 19-05 IMEX assertGroups round-trip

tech-stack:
  added: []
  patterns:
    - "summarizeBodyRule: assertGroups non-empty → || between groups, && within group (D-08)"
    - "Query/Header summarize methods unchanged — no OR language (D-09)"

key-files:
  created: []
  modified:
    - src/main/java/com/mockboard/logging/AttributionBuilder.java
    - src/test/java/com/mockboard/logging/AttributionBuilderTest.java

key-decisions:
  - "Extracted summarizeAssertGroup helper for within-group && join (minimal DRY)"
  - "No AttributionPayload schema change — try-match/call-log consume existing matchedBodyRule field (D-09)"

patterns-established:
  - "Attribution OR vocabulary: body json_assert prefix + || between groups only on JSON_ASSERT body dimension"

requirements-completed: [OR-04]

coverage:
  - id: D1
    description: summarizeBodyRule joins assertGroups with || between groups and && within group (D-08 golden)
    requirement: OR-04
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/logging/AttributionBuilderTest.java#jsonAssertGroupsSummarizesWithOrJoiners"
        status: pass
      - kind: unit
        ref: "src/test/java/com/mockboard/logging/AttributionBuilderTest.java#jsonAssertGroupsWinIgnoresFlatAssertsInSummary"
        status: pass
      - kind: unit
        ref: "mvn -q test -Dtest=AttributionBuilderTest"
        status: pass
    human_judgment: false
  - id: D2
    description: Flat asserts[] summary byte-stable; Q/H summarize methods untouched (D-09)
    requirement: OR-04
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/logging/AttributionBuilderTest.java#jsonAssertBodyRuleSummarizesPathAndOpPairs"
        status: pass
      - kind: unit
        ref: "src/test/java/com/mockboard/logging/AttributionBuilderTest.java#buildFlowsGroupedBodyRuleThroughAttributionPayloadWithoutSchemaChange"
        status: pass
    human_judgment: false
  - id: D3
    description: No client-side parallel body attribution string builder in mock-board-ui (D-09)
    requirement: OR-04
    verification: []
    human_judgment: true
    rationale: Grep confirmed TryMatchPanel/CallLogsPage consume server matchedBodyRule; matchSummaries.ts is form-display only — no automated UI attribution builder test in this plan scope

duration: 20min
completed: 2026-08-03
status: complete
---

# Phase 19 Plan 03: AttributionBuilder OR Group Summaries Summary

**AttributionBuilder body JSON_ASSERT summaries join assert groups with `||` while Query/Header remain AND-only; try-match and call logs inherit via existing `build()` (OR-04).**

## Performance

- **Duration:** 20 min
- **Started:** 2026-08-03T10:52:00Z
- **Completed:** 2026-08-03T11:12:00Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments

- Extended `summarizeBodyRule` with groups-win branch: non-empty `assertGroups` → `&&` within group, `||` between groups, prefix `body json_assert` (D-08)
- Flat `asserts[]` path unchanged when groups absent; groups-win ignores flat asserts when both present (engine parity D-02)
- Added golden tests for D-08 example form and groups-win summary precedence
- Verified `AttributionBuilder.build()` flows OR body summaries through `matchedBodyRule` without AttributionPayload schema change (D-09)
- Confirmed `summarizeQueryRules` / `summarizeHeaderRules` untouched; UI grep shows no parallel React attribution builder

## Task Commits

Each task was committed atomically:

1. **Task 1: summarizeBodyRule grouped || joiners (D-08)** - `2a83c9f` (test RED) + `fdd97e1` (feat GREEN)
2. **Task 2: Confirm try-match/call-log wiring unchanged (D-09)** - `9b939c4` (test)

## Files Created/Modified

- `src/main/java/com/mockboard/logging/AttributionBuilder.java` — assertGroups summary branch + `summarizeAssertGroup` helper
- `src/test/java/com/mockboard/logging/AttributionBuilderTest.java` — OR golden, groups-win, D-09 build() wiring tests

## Decisions Made

- Used private `summarizeAssertGroup` for within-group join — keeps `summarizeBodyRule` readable without new types
- Empty inner group renders as empty string in group slot (validator rejects at save; runtime soft-miss path unchanged)

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Attribution OR vocabulary ready for Wave 4 UI (`MatchingRuleFields` + `matchSummaries` alignment — 19-04)
- IMEX round-trip (19-05) can proceed independently of UI

## Self-Check: PASSED

- FOUND: src/main/java/com/mockboard/logging/AttributionBuilder.java
- FOUND: src/test/java/com/mockboard/logging/AttributionBuilderTest.java
- FOUND: .planning/phases/19-or-assert-groups/19-03-SUMMARY.md
- FOUND: 2a83c9f, fdd97e1, 9b939c4

---
*Phase: 19-or-assert-groups*
*Completed: 2026-08-03*

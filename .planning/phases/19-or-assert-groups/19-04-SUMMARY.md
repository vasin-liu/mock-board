---
phase: 19-or-assert-groups
plan: 04
subsystem: ui
tags: [json-assert, assert-groups, matching-rule-fields, vitest, or-03]

requires:
  - phase: 19-or-assert-groups
    plan: 02
    provides: BranchConfigValidator assertGroups validation + ProblemDetail pointers
provides:
  - Nested bodyAssertGroups Form.List editor with 组内且/组间或 chrome
  - D-03 buildBodyRule/bodyRuleToForm save/load mappers
  - matchingHelp 条件关系 + matchSummaries 且/或 group helpers
  - Vitest OR-03 gates (MatchingRuleFields, matchingHelp, matchSummaries)
affects:
  - 19-05 IMEX round-trip (UI wire shape for assertGroups)

tech-stack:
  added: []
  patterns:
    - "bodyAssertGroups nested Form.List; single group → flat asserts; multi → assertGroups only (D-03)"
    - "Group delete hidden when one group; OR divider between Cards (UI-SPEC)"

key-files:
  created: []
  modified:
    - mock-board-ui/src/api/endpoints.ts
    - mock-board-ui/src/components/MatchingRuleFields.tsx
    - mock-board-ui/src/components/MatchingRuleFields.test.tsx
    - mock-board-ui/src/components/EndpointDrawer.tsx
    - mock-board-ui/src/matching/matchingHelp.ts
    - mock-board-ui/src/matching/matchingHelp.test.ts
    - mock-board-ui/src/matching/matchSummaries.ts
    - mock-board-ui/src/matching/matchSummaries.test.ts

key-decisions:
  - "Group aggregate summary shown only when group has ≥2 rows (avoids duplicate with row summary)"
  - "Save-error ProblemDetail assertGroups[g][i].path field highlighting deferred to manual 19-UI-SPEC sign-off"

patterns-established:
  - "Form.Item shouldUpdate on entire bodyAssertGroups JSON for nested list dynamic summaries"

requirements-completed: [OR-03]

coverage:
  - id: D1
    description: Nested assert-group editor with add/remove groups and rows (D-10)
    requirement: OR-03
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/MatchingRuleFields.test.tsx#body assert OR groups"
        status: pass
      - kind: unit
        ref: "cd mock-board-ui && npm test -- --run src/components/MatchingRuleFields.test.tsx"
        status: pass
    human_judgment: false
  - id: D2
    description: D-03 save policy — single group flat asserts; multi-group assertGroups only
    requirement: OR-03
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/MatchingRuleFields.test.tsx#mapper: D-03"
        status: pass
    human_judgment: false
  - id: D3
    description: Help/summaries 组内且、组间或 copy; Q/H help unchanged (D-11/D-12)
    requirement: OR-03
    verification:
      - kind: unit
        ref: "mock-board-ui/src/matching/matchingHelp.test.ts"
        status: pass
      - kind: unit
        ref: "mock-board-ui/src/matching/matchSummaries.test.ts#summarizeBodyAssertGroup"
        status: pass
    human_judgment: false
  - id: D4
    description: Save-error ProblemDetail field path highlighting in drawer form
    requirement: OR-03
    verification: []
    human_judgment: true
    rationale: "Deferred to manual 19-UI-SPEC sign-off per plan; server paths verified in Plan 02"

duration: 38min
completed: 2026-08-03
status: complete
---

# Phase 19 Plan 04: MatchingRuleFields Assert Groups UI + Help/Summaries Summary

**Nested OR assert-group editor with D-03 wire mappers, Chinese 组内且/组间或 chrome, and Vitest OR-03 gates.**

## Performance

- **Duration:** 38 min
- **Started:** 2026-08-03T10:58:00Z
- **Completed:** 2026-08-03T11:36:00Z
- **Tasks:** 2
- **Files modified:** 8

## Accomplishments

- Replaced flat `bodyAsserts` Form.List with nested `bodyAssertGroups` — Card chrome, OR dividers, 添加 OR 组 / 添加断言 CTAs, data-testids per 19-UI-SPEC
- `buildBodyRule` / `bodyRuleToForm` enforce D-03: one non-empty group → flat `asserts`; ≥2 groups → `assertGroups` only (never dual-write)
- `BodyRule.assertGroups?: BodyAssert[][]` on client type; EndpointDrawer wired to new form field
- Client caps: disable add at 8 groups / 32 total rows (D-04 affordance)
- `getBodyTabHelp` 条件关系 section with 组内且、组间或; Query/Header help untouched (D-12)
- `summarizeBodyAssertGroup` / `summarizeBodyAssertGroups` with Chinese 且 / 或 joiners

## Task Commits

1. **Task 1 RED:** `ea166f2` — failing tests + `assertGroups` type
2. **Task 1 GREEN:** `e8794d1` — nested editor + D-03 mappers + EndpointDrawer
3. **Task 2:** `13b7a65` — matchingHelp + matchSummaries OR copy + tests

## Files Created/Modified

- `mock-board-ui/src/components/MatchingRuleFields.tsx` — nested groups UI, mappers, intro copy
- `mock-board-ui/src/components/MatchingRuleFields.test.tsx` — D-03 + UI-SPEC OR chrome tests
- `mock-board-ui/src/components/EndpointDrawer.tsx` — `bodyAssertGroups` form field + validation
- `mock-board-ui/src/api/endpoints.ts` — `assertGroups` on `BodyRule`
- `mock-board-ui/src/matching/matchingHelp.ts` — 条件关系 help (D-11)
- `mock-board-ui/src/matching/matchingHelp.test.ts` — 组内且、组间或 assertion
- `mock-board-ui/src/matching/matchSummaries.ts` — group summary helpers
- `mock-board-ui/src/matching/matchSummaries.test.ts` — 且/或 joiner tests

## Decisions Made

- Group aggregate summary rendered only when a group has ≥2 rows (row summary suffices for single-row groups)
- ProblemDetail `assertGroups[g][i].path` field highlighting in drawer deferred to manual UI-SPEC sign-off (not blocking OR-03)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Duplicate summary text broke RTL queries**
- **Found during:** Task 1
- **Issue:** Row + group summaries both emitted identical text for single-row groups; `findByText` failed with multiple matches
- **Fix:** Hide group aggregate summary when group has fewer than 2 rows
- **Files modified:** `MatchingRuleFields.tsx`
- **Commit:** `e8794d1`

**2. [Rule 3 - Blocker] EndpointDrawer still referenced bodyAsserts**
- **Found during:** Task 1 verification
- **Issue:** Plan listed MatchingRuleFields mappers only; drawer save/load still used removed field
- **Fix:** Migrated `BranchFormValues` and validation to `bodyAssertGroups`
- **Files modified:** `EndpointDrawer.tsx`
- **Commit:** `e8794d1`

## Issues Encountered

None blocking.

## User Setup Required

None.

## Next Phase Readiness

- Ready for 19-05 IMEX assertGroups round-trip IT + docs
- Manual UI-SPEC sign-off pending for save-error field path display (D4 coverage)

## Self-Check: PASSED

- FOUND: mock-board-ui/src/components/MatchingRuleFields.tsx
- FOUND: mock-board-ui/src/matching/matchingHelp.ts
- FOUND: mock-board-ui/src/matching/matchSummaries.ts
- FOUND: .planning/phases/19-or-assert-groups/19-04-SUMMARY.md
- FOUND: ea166f2, e8794d1, 13b7a65
- VERIFY: 57/57 Vitest tests pass (MatchingRuleFields + matchingHelp + matchSummaries)

---
*Phase: 19-or-assert-groups*
*Completed: 2026-08-03*

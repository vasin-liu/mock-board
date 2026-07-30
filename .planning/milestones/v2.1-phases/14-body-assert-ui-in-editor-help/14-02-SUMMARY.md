---
phase: 14-body-assert-ui-in-editor-help
plan: 02
subsystem: ui
tags: [react, antd, vitest, body-assert, matching-rules]

requires:
  - phase: 14-body-assert-ui-in-editor-help
    provides: JsonAssertOp/BodyAssert/JSON_ASSERT types + summarizeBodyAssert + needsAssertValueField
provides:
  - BodyTier Segmented + path assert Form.List (BODY-01 / D-01…D-07)
  - buildBodyRule/bodyRuleToForm JSON_ASSERT round-trip (D-13)
  - Legacy JSON_PATH Alert + convert → NOT_EMPTY (BODY-03 / D-08/D-09)
affects:
  - 14-03 Collapse matching help + op tooltips
  - 14-04 EndpointDrawer load/save round-trip polish

tech-stack:
  added: []
  patterns:
    - Segmented bodyTier with opposing-field clear on switch (D-02)
    - Assert Form.List + needsAssertValueField value gating + summarizeBodyAssert under rows

key-files:
  created:
    - mock-board-ui/src/components/MatchingRuleFields.test.tsx
  modified:
    - mock-board-ui/src/components/MatchingRuleFields.tsx
    - mock-board-ui/src/matching/matchSummaries.ts
    - mock-board-ui/src/components/EndpointDrawer.tsx

key-decisions:
  - "Re-export needsAssertValueField from MatchingRuleFields; keep implementation in matchSummaries to avoid circular import"
  - "Segmented controlled via setFieldValue + hidden Form.Item so tier onChange can clear opposing fields"
  - "Minimal EndpointDrawer bodyTier/bodyAsserts wiring so new buildBodyRule signature compiles (full round-trip polish in 14-04)"

patterns-established:
  - "Body tab: Segmented whole|path_assert → Form.List asserts with Chinese summary under each row"
  - "Legacy JSON_PATH: info Alert + primary convert; never auto-convert on load"

requirements-completed: [BODY-01, BODY-03]

coverage:
  - id: D1
    description: "Two-tier Body UX maps path_assert to JSON_ASSERT Form.List (BODY-01 / D-01)"
    requirement: BODY-01
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/MatchingRuleFields.test.tsx#body assert"
        status: pass
    human_judgment: false
  - id: D2
    description: "Tier switch clears opposing fields; value visibility EQ|CONTAINS|REGEX; Chinese summary under rows (D-02…D-07)"
    requirement: BODY-01
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/MatchingRuleFields.test.tsx#body assert: switching tier|value hidden|Chinese summary"
        status: pass
    human_judgment: false
  - id: D3
    description: "Legacy JSON_PATH Alert + optional convert to NOT_EMPTY without auto-convert (BODY-03 / D-08/D-09)"
    requirement: BODY-03
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/MatchingRuleFields.test.tsx#JSON_PATH convert"
        status: pass
    human_judgment: false
  - id: D4
    description: "buildBodyRule/bodyRuleToForm round-trip JSON_ASSERT asserts[] (D-13)"
    requirement: BODY-01
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/MatchingRuleFields.test.tsx#mapper"
        status: pass
    human_judgment: false

duration: 25min
completed: 2026-07-30
status: complete
---

# Phase 14 Plan 02: Body tier + assert Form.List + legacy convert Summary

**Interactive Body authoring: Segmented Whole vs Path asserts, Chinese per-row summaries, optional JSON_PATH→NOT_EMPTY convert, and mappers that round-trip JSON_ASSERT.**

## Performance

- **Duration:** 25 min
- **Started:** 2026-07-30T00:25:09Z
- **Completed:** 2026-07-30T00:50:00Z
- **Tasks:** 3/3
- **Files modified:** 4

## Accomplishments

- Extended `buildBodyRule` / `bodyRuleToForm` for `bodyTier` + `bodyAsserts` (D-13); exported `needsAssertValueField`.
- Rebuilt `BodyRuleFields` with `body-tier-segmented`, clear link, whole-body Select (no `JSON_ASSERT`, legacy JSON_PATH label), path assert `Form.List` with value gating + `summarizeBodyAssert` under rows.
- Legacy `JSON_PATH` info Alert + `转换为路径断言` → single `NOT_EMPTY` assert; no auto-convert on load.
- Green Vitest: mapper + body assert + JSON_PATH convert (13 tests).

## Task Commits

| Task | Commit | Message |
|------|--------|---------|
| 1 | `e682f24` | feat(14-02): extend body mappers for JSON_ASSERT round-trip |
| 2 | `d75a671` | feat(14-02): Body tier Segmented and path assert Form.List |
| 3 | `ce9fb1b` | feat(14-02): legacy JSON_PATH Alert convert to NOT_EMPTY |

## Verification

- `npx vitest run src/components/MatchingRuleFields.test.tsx -t "mapper"` — pass
- `npx vitest run src/components/MatchingRuleFields.test.tsx -t "body assert"` — pass
- `npx vitest run src/components/MatchingRuleFields.test.tsx -t "JSON_PATH convert"` — pass
- Full file: 13 tests passed

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] EndpointDrawer mapper call sites**
- **Found during:** Task 1
- **Issue:** New `buildBodyRule(bodyTier, …)` signature broke `EndpointDrawer` compile/load-save.
- **Fix:** Added `bodyTier` / `bodyAsserts` on `BranchFormValues` and wired `branchToForm` / `buildBranchPayload` / default branch. Full drawer UX polish remains 14-04.
- **Files modified:** `EndpointDrawer.tsx`
- **Commit:** `e682f24`

**Total deviations:** 1 auto-fixed (Rule 3). **Impact:** Unblocks compile; 14-04 still owns end-to-end drawer round-trip polish.

## Known Stubs

None — Body interactive UI complete for BODY-01/03; HELP Collapse deferred to 14-03.

## Threat Flags

None beyond plan threat model (Typography.Text summaries; client required/REGEX max 512; no new packages).

## Next Steps

Ready for **14-03** — Collapse「匹配规则说明」+ op/type tooltips from `matchingHelp.ts`.

## Self-Check: PASSED

- FOUND: mock-board-ui/src/components/MatchingRuleFields.tsx
- FOUND: mock-board-ui/src/components/MatchingRuleFields.test.tsx
- FOUND commits: e682f24, d75a671, ce9fb1b

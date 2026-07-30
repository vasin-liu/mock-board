---
phase: 14-body-assert-ui-in-editor-help
plan: 03
subsystem: ui
tags: [react, antd, vitest, matching-help, tooltips]

requires:
  - phase: 14-body-assert-ui-in-editor-help
    provides: matchingHelp.ts getters + JSON_ASSERT_OP_HELP / QH help maps (14-01); Body tier UI (14-02)
provides:
  - MatchingRulesHelp Collapse on Query/Header/Body (HELP-01 / D-10)
  - Op and Q/H type Select tooltips from matchingHelp (HELP-02 / D-11/D-12)
affects:
  - 14-04 EndpointDrawer load/save round-trip polish
  - Phase 15 QH compact-row reuse of help patterns

tech-stack:
  added: []
  patterns:
    - MatchingRulesHelp ghost/small Collapse mirror ScriptApiCheatSheet (no defaultActiveKey)
    - optionsFromHelp + optionRender Tooltip + option title from formatTooltipTitle

key-files:
  created:
    - mock-board-ui/src/components/MatchingRulesHelp.tsx
  modified:
    - mock-board-ui/src/components/MatchingRuleFields.tsx
    - mock-board-ui/src/components/MatchingRuleFields.test.tsx

key-decisions:
  - "Extract MatchingRulesHelp.tsx; Collapse before section helpers on each tab"
  - "Build QUERY/HEADER/ASSERT Select options from matchingHelp maps; optionRender Tooltip + title a11y fallback"

patterns-established:
  - "Per-tab matching-rules-help-{query|header|body} Collapse collapsed by default"
  - "Select help labels/tooltips owned solely by matchingHelp.ts"

requirements-completed: [HELP-01, HELP-02]

coverage:
  - id: D1
    description: "Query/Header/Body Collapse 匹配规则说明 collapsed by default; expands on click (HELP-01 / D-10)"
    requirement: HELP-01
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/MatchingRuleFields.test.tsx#匹配规则说明"
        status: pass
    human_judgment: false
  - id: D2
    description: "Disabled MatchingRuleFields hides matching-rules-help-* panels"
    requirement: HELP-01
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/MatchingRuleFields.test.tsx#匹配规则说明: disabled"
        status: pass
    human_judgment: false
  - id: D3
    description: "Assert op + Query type Select options use matchingHelp short labels and title tooltips (HELP-02 / D-11)"
    requirement: HELP-02
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/MatchingRuleFields.test.tsx#操作符|tooltip"
        status: pass
    human_judgment: false
  - id: D4
    description: "matchingHelp enum-sync regression remains green unfiltered (D-12)"
    requirement: HELP-02
    verification:
      - kind: unit
        ref: "mock-board-ui/src/matching/matchingHelp.test.ts"
        status: pass
    human_judgment: false

duration: 31min
completed: 2026-07-30
status: complete
---

# Phase 14 Plan 03: Per-tab matching help + op/type tooltips Summary

**In-editor「匹配规则说明」Collapse on Query/Header/Body plus Select tooltips sourced only from matchingHelp.ts (HELP-01/HELP-02).**

## Performance

- **Duration:** 31 min
- **Started:** 2026-07-30T00:59:10Z
- **Completed:** 2026-07-30T01:30:00Z
- **Tasks:** 2/2
- **Files modified:** 3

## Accomplishments

- Added `MatchingRulesHelp` (ghost/small, marginBottom 8, no defaultActiveKey) with testids `matching-rules-help-query|header|body`.
- Wired Collapse at top of each enabled tab from `getQueryTabHelp` / `getHeaderTabHelp` / `getBodyTabHelp`; omitted when `disabled`.
- Built Query/Header type and assert op Select options from matchingHelp maps; `optionRender` Tooltip + `title` from `formatTooltipTitle`.
- Vitest green: 匹配规则说明 (2), 操作符|tooltip (2); full MatchingRuleFields 17/17; matchingHelp.test.ts 5/5 unfiltered.

## Task Commits

| Task | Commit | Message |
|------|--------|---------|
| 1–2 | `9cc9277` | feat(14-03): Collapse matching help + Select tooltips from matchingHelp |

Tasks share `MatchingRuleFields.tsx`; shipped as one atomic feat commit.

## Verification

- `npx vitest run src/components/MatchingRuleFields.test.tsx -t "匹配规则说明"` — pass
- `npx vitest run src/matching/matchingHelp.test.ts` — pass (unfiltered)
- `npx vitest run src/components/MatchingRuleFields.test.tsx -t "操作符|tooltip"` — pass
- Full MatchingRuleFields.test.tsx — 17 passed

## Deviations from Plan

None - plan executed exactly as written.

## Known Stubs

None — HELP-01/HELP-02 interactive help complete for Phase 14.

## Threat Flags

None beyond plan threat model (Typography/text Collapse children; no HTML injection; no new packages).

## Next Steps

Ready for **14-04** — EndpointDrawer load/save round-trip polish for bodyTier/bodyAsserts.

## Self-Check: PASSED

- FOUND: mock-board-ui/src/components/MatchingRulesHelp.tsx
- FOUND: mock-board-ui/src/components/MatchingRuleFields.tsx
- FOUND: mock-board-ui/src/components/MatchingRuleFields.test.tsx
- FOUND commit: 9cc9277

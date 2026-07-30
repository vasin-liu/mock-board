---
phase: 15-query-header-matchingrulefields-polish
plan: 03
subsystem: ui
tags: [MatchingRuleFields, RuleListFields, QH-02, QH-03, vitest, quick-add, matchSummaries]

requires:
  - phase: 15-query-header-matchingrulefields-polish
    provides: summarizeQueryRule / summarizeHeaderRule (15-01)
  - phase: 15-query-header-matchingrulefields-polish
    provides: Compact RuleListFields hide/clear + value required (15-02)
provides:
  - Quick-add 精确/存在/正则 Buttons above 添加条件 for Query/Header (D-05/D-06, QH-02)
  - Under-row Typography.Text summaries via summarizeQueryRule/HeaderRule (D-07/D-08, QH-03)
  - QH-02 / QH-03 Vitest+RTL coverage (D-09)
affects:
  - 15-04 D-10 mapper smoke + full suite gate

tech-stack:
  added: []
  patterns:
    - "Q/H quick-add: Space wrap size=small Buttons + data-testid ${listKey}-quick-{exact|present|regex}"
    - "Q/H under-row summary: Form.Item noStyle shouldUpdate + Typography.Text secondary (mirror Body asserts)"

key-files:
  created: []
  modified:
    - mock-board-ui/src/components/MatchingRuleFields.tsx
    - mock-board-ui/src/components/MatchingRuleFields.test.tsx

key-decisions:
  - "15-03: Quick-add row above dashed 添加条件 (UI-SPEC); no ABSENT shortcut (D-05)"
  - "15-03: Summaries from matchSummaries only — matchingHelp untouched (D-08)"

patterns-established:
  - "Prefer getByTestId for quick-add — avoid getByRole button name 存在 (Select shortLabel collision)"
  - "Outer div qh-row-mb=16 wraps Flex + summary; Flex marginBottom removed"

requirements-completed: [QH-02, QH-03]

coverage:
  - id: D1
    description: "Quick-add 精确/存在/正则 via add({ type }) above 添加条件; no ABSENT shortcut"
    requirement: QH-02
    verification:
      - kind: unit
        ref: mock-board-ui/src/components/MatchingRuleFields.test.tsx#QH-02 quick-add presets
        status: pass
    human_judgment: false
  - id: D2
    description: "Under-row Chinese summary query.id 精确 = \"42\" via summarizeQueryRule"
    requirement: QH-03
    verification:
      - kind: unit
        ref: mock-board-ui/src/components/MatchingRuleFields.test.tsx#QH-03 under-row Chinese summaries
        status: pass
    human_judgment: false
  - id: D3
    description: "Header quick-add testid headerRules-quick-exact on Header tab"
    requirement: QH-02
    verification:
      - kind: unit
        ref: mock-board-ui/src/components/MatchingRuleFields.test.tsx#QH-02 headerRules-quick-exact
        status: pass
    human_judgment: false

duration: 20min
completed: 2026-07-30
status: complete
---

# Phase 15 Plan 03: Quick-add + under-row summaries Summary

**Query/Header RuleListFields gain three quick-add presets (精确/存在/正则) and muted Chinese per-row summaries from matchSummaries; QH-02/QH-03 Vitest green.**

## Performance

- **Duration:** 20 min
- **Started:** 2026-07-30T05:04:45Z
- **Completed:** 2026-07-30T05:22:00Z
- **Tasks:** 2/2
- **Files modified:** 2

## Accomplishments

- Quick-add Space (精确 → EXACT, 存在 → PRESENT, 正则 → REGEX) above dashed 添加条件; all disabled when list disabled; no ABSENT shortcut
- Under-row `Typography.Text type="secondary"` via `summarizeQueryRule` / `summarizeHeaderRule` watching name/type/value
- Vitest RTL: quick-exact/present insert, locked `query.id 精确 = "42"`, Header quick-exact testid

## Task Commits

1. **Task 1: Quick-add Buttons + under-row summaries** - `85030ac` (feat)
2. **Task 2: Vitest RTL for QH-02 / QH-03** - `e3b326b` (test)

**Plan metadata:** docs commit on `main` (`docs(15-03): complete quick-add + under-row summaries plan`)

## Files Created/Modified

- `mock-board-ui/src/components/MatchingRuleFields.tsx` — Space quick-add + outer row wrapper + summary Form.Item
- `mock-board-ui/src/components/MatchingRuleFields.test.tsx` — QH-02 / QH-03 describes

## Decisions Made

- Quick-add sits **above** dashed 添加条件 (`Space wrap`, `marginBottom: 8`) per UI-SPEC
- Summary text nodes only — no `dangerouslySetInnerHTML` (T-15-01)
- EndpointDrawer.test.tsx TS2345 left deferred (pre-existing; out of scope)

## Deviations from Plan

None - plan executed exactly as written.

**Deferred (scope boundary, not a Rule 1–3 fix):** `npx tsc -p tsconfig.app.json --noEmit` still fails on pre-existing `EndpointDrawer.test.tsx` TS2345 (`{ ok: true }` missing `endpoint`). Left untouched per executor brief.

## Verification

```
cd mock-board-ui; npx vitest run src/components/MatchingRuleFields.test.tsx -t "QH-02|QH-03"
→ Test Files 1 passed; Tests 4 passed | 20 skipped (exit 0)
```

## Issues Encountered

None

## Threat Flags

None — summary rendering uses React text children only (T-15-01 mitigated as planned).

## Known Stubs

None

## Next Phase Readiness

Ready for **15-04** (D-10 mapper smoke + full MatchingRuleFields / matchSummaries suite gate). QH-02 and QH-03 UI complete.

## Self-Check: PASSED

- FOUND: `mock-board-ui/src/components/MatchingRuleFields.tsx` (quick-exact / summarizeQueryRule)
- FOUND: `mock-board-ui/src/components/MatchingRuleFields.test.tsx` (QH-02 / QH-03)
- FOUND: commit `85030ac`
- FOUND: commit `e3b326b`

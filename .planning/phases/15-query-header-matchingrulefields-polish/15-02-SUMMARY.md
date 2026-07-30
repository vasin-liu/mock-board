---
phase: 15-query-header-matchingrulefields-polish
plan: 02
subsystem: ui
tags: [MatchingRuleFields, RuleListFields, QH-01, vitest, compact-row, PRESENT, ABSENT]

requires:
  - phase: 15-query-header-matchingrulefields-polish
    provides: summarizeQueryRule / summarizeHeaderRule (15-01; not wired in this plan)
provides:
  - Compact placeholder-only Query/Header RuleListFields Flex (D-01)
  - PRESENT/ABSENT value hide + setFieldValue clear + visible-value required (D-03/D-04)
  - Empty-state copy mentioning 快捷添加 (D-02)
  - QH-01 Vitest hide/clear + compact placeholder cases (D-09)
affects:
  - 15-03 quick-add + under-row summaries
  - 15-04 D-10 mapper smoke + full suite gate

tech-stack:
  added: []
  patterns:
    - "Q/H RuleListFields: no Form.Item labels; placeholders + aria-label; Flex align=center; delete without marginTop:30"
    - "Mirror Body assert Select.onChange → setFieldValue clear when !needsValueField"

key-files:
  created: []
  modified:
    - mock-board-ui/src/components/MatchingRuleFields.tsx
    - mock-board-ui/src/components/MatchingRuleFields.test.tsx

key-decisions:
  - "15-02: Value placeholder/aria switches EXACT→期望值 REGEX→正则表达式; required message 请输入值 (D-04)"
  - "15-02: Empty-state mentions 快捷添加 before quick-add UI exists (D-02 / plan 03 wires buttons)"

patterns-established:
  - "QH compact rows prefer getByPlaceholderText / combobox+portal over getByLabelText"
  - "RuleListFields clear-on-type uses Form.Item shouldUpdate setFieldValue like Body asserts"

requirements-completed: [QH-01]

coverage:
  - id: D1
    description: "Compact Q/H rows — placeholders only, no Form.Item labels, delete aligned"
    requirement: QH-01
    verification:
      - kind: other
        ref: "rg label= absent on RuleListFields name/type/value; Flex align=center; no marginTop:30 on Q/H delete"
        status: pass
    human_judgment: false
  - id: D2
    description: "PRESENT/ABSENT hide value + clear on type change; visible value required"
    requirement: QH-01
    verification:
      - kind: unit
        ref: mock-board-ui/src/components/MatchingRuleFields.test.tsx#QH-01 compact Query/Header rows
        status: pass
    human_judgment: false
  - id: D3
    description: "Empty-state copy mentions 快捷添加 for Query and Header"
    requirement: QH-01
    verification:
      - kind: other
        ref: "QueryRuleList/HeaderRuleList emptyText include 快捷添加"
        status: pass
    human_judgment: false

duration: 20min
completed: 2026-07-30
status: complete
---

# Phase 15 Plan 02: RuleListFields compact + hide/clear Summary

**Query/Header `RuleListFields` are compact placeholder-only Flex rows with PRESENT/ABSENT value hide+clear and client `请输入值` required; QH-01 Vitest green.**

## Performance

- **Duration:** 20 min
- **Started:** 2026-07-30T04:36:31Z
- **Completed:** 2026-07-30T04:56:15Z
- **Tasks:** 2/2
- **Files modified:** 2

## Accomplishments

- Removed Q/H per-field Form.Item labels; placeholders + aria-labels; Flex `align="center"`; delete without `marginTop: 30`
- Type Select `onChange` clears row `value` via `setFieldValue` when `!needsValueField`; visible value has `required: 请输入值`
- Updated Query/Header empty-state strings to mention 快捷添加 (D-02)
- Vitest QH-01: EXACT placeholders, PRESENT hide, EXACT→PRESENT→EXACT clear proof

## Task Commits

| Task | Commit | Description |
|------|--------|-------------|
| 1 | `edd706c` | feat(15-02): compact RuleListFields hide/clear + value required |
| 2 | `52a8919` | test(15-02): Vitest QH-01 hide/clear and compact placeholders |

## Deviations from Plan

### Auto-fixed Issues

None - plan executed exactly as written for in-scope files.

### Out-of-scope / deferred

**1. [Scope boundary] Pre-existing `tsc` failure in EndpointDrawer.test.tsx**
- **Found during:** Task 1 verify (`npx tsc -p tsconfig.app.json --noEmit`)
- **Issue:** `EndpointDrawer.test.tsx:963` TS2345 — `{ ok: true }` missing `endpoint` on `UpdateEndpointResult`
- **Action:** Not fixed (user + plan: deferred; unrelated to RuleListFields). No MatchingRuleFields TS errors; Vitest QH-01 green.
- **Impact:** Plan acceptance “tsc exits 0” blocked by pre-existing noise only (same as 15-01)

**Total deviations:** 0 auto-fixed; 1 deferred pre-existing.

## Verification Results

| Check | Result |
|-------|--------|
| `npx vitest run …MatchingRuleFields.test.tsx -t "QH-01" --maxWorkers=1` | PASS — 3 tests |
| RuleListFields no label on name/type/value | PASS |
| setFieldValue clear on !needsValueField | PASS |
| Empty-state 快捷添加 Query + Header | PASS |
| buildQueryRules / buildHeaderRules omit-value via needsValueField | PASS (unchanged) |
| body assert / 匹配规则说明 describes intact | PASS |
| `npx tsc -p tsconfig.app.json --noEmit` | FAIL — pre-existing EndpointDrawer.test.tsx only |

## Threat surface

T-15-02 mitigated: clear form value on PRESENT/ABSENT; mappers still omit value on save. No new packages. No summary HTML yet (plan 03).

## Known Stubs

None. Empty-state mentions 快捷添加 before plan 03 wires quick-add buttons — intentional copy ahead of UI (D-02).

## Next

Ready for **15-03** (quick-add presets + under-row Chinese summaries).

## Self-Check: PASSED

- FOUND: `mock-board-ui/src/components/MatchingRuleFields.tsx`
- FOUND: `mock-board-ui/src/components/MatchingRuleFields.test.tsx`
- FOUND: commits `edd706c`, `52a8919` (15-02)
- FOUND: describe `QH-01 compact Query/Header rows`
- FOUND: emptyText includes 快捷添加 for Query and Header

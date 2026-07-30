---
phase: 15-query-header-matchingrulefields-polish
plan: 01
subsystem: ui
tags: [matchSummaries, QH-03, vitest, chinese-summary, query, header]

requires:
  - phase: 14-body-assert-ui-in-editor-help
    provides: matchSummaries.ts truncatePreview + Body summarizeBodyAssert pattern (D-06/D-07)
provides:
  - summarizeQueryRule / summarizeHeaderRule with locked D-07 Chinese formats
  - QH-03 Vitest locked exemplars in matchSummaries.test.ts
affects:
  - 15-02 RuleListFields compact + value hide
  - 15-03 under-row Typography summaries + quick-add

tech-stack:
  added: []
  patterns:
    - "Named-match summarizer: shared summarizeNamedMatchRule(scope, row) with Q/H verb map separate from Body OP_VERB and matchingHelp shortLabels"
    - "EXACT uses 精确 = \"preview\"; REGEX bare truncatePreview; blank name → （请填写名称）"

key-files:
  created: []
  modified:
    - mock-board-ui/src/matching/matchSummaries.ts
    - mock-board-ui/src/matching/matchSummaries.test.ts

key-decisions:
  - "15-01: Shared summarizeNamedMatchRule(query|header) — one verb map, two thin exports (D-07/D-08)"
  - "15-01: Q/H EXACT verb is 精确 (not Body 等于 / Select 精确值)"

patterns-established:
  - "QH-03 summaries live only in matchSummaries.ts; matchingHelp.ts untouched"
  - "Default missing type to EXACT; PRESENT/ABSENT are verb-only lines"

requirements-completed: [QH-03]

coverage:
  - id: D1
    description: "summarizeQueryRule / summarizeHeaderRule emit locked Chinese D-07 formats"
    requirement: QH-03
    verification:
      - kind: unit
        ref: mock-board-ui/src/matching/matchSummaries.test.ts#summarizeQueryRule / summarizeHeaderRule (QH-03)
        status: pass
    human_judgment: false
  - id: D2
    description: "Body summarizeBodyAssert + truncatePreview remain green alongside QH helpers"
    requirement: QH-03
    verification:
      - kind: unit
        ref: mock-board-ui/src/matching/matchSummaries.test.ts#summarizeBodyAssert (BODY-02 / D-06 / D-07)
        status: pass
    human_judgment: false
  - id: D3
    description: "D-08 ownership — matchingHelp.ts has no summarizeQueryRule"
    requirement: QH-03
    verification:
      - kind: other
        ref: "rg summarizeQueryRule matchingHelp.ts → 0 matches; matchingHelp not in plan commits"
        status: pass
    human_judgment: false

duration: 8min
completed: 2026-07-30
status: complete
---

# Phase 15 Plan 01: matchSummaries Query/Header helpers + Vitest Summary

**Pure `summarizeQueryRule` / `summarizeHeaderRule` emit locked Chinese D-07 strings (`query.id 精确 = "42"`, `header.Authorization 存在`) with green Vitest; Body helpers unchanged.**

## Performance

- **Duration:** 8 min
- **Started:** 2026-07-30T04:13:59Z
- **Completed:** 2026-07-30T04:22:38Z
- **Tasks:** 2/2
- **Files modified:** 2

## Accomplishments

- Added shared `summarizeNamedMatchRule` with locked verbs 精确 / 正则 / 存在 / 不存在 and `query.` / `header.` prefixes
- Vitest QH-03 describe covers EXACT exemplar, PRESENT, REGEX bare pattern, blank-name placeholder, ABSENT, empty EXACT, truncate at 24
- Body `summarizeBodyAssert` suite still passes (14 tests total green)

## Task Commits

| Task | Commit | Description |
|------|--------|-------------|
| 1 | `9e5a58e` | feat(15-01): add summarizeQueryRule / summarizeHeaderRule |
| 2 | `14d502f` | test(15-01): Vitest locked QH-03 Query/Header summaries |

## Deviations from Plan

### Auto-fixed Issues

None - plan executed exactly as written for in-scope files.

### Out-of-scope / deferred

**1. [Scope boundary] Pre-existing `tsc` failure in EndpointDrawer.test.tsx**
- **Found during:** Task 1 verify (`npx tsc -p tsconfig.app.json --noEmit`)
- **Issue:** `EndpointDrawer.test.tsx:963` TS2345 — `{ ok: true }` missing `endpoint` on `UpdateEndpointResult`
- **Action:** Not fixed (unrelated to matchSummaries). Logged in `deferred-items.md`. No `matchSummaries` TS errors; Vitest green.
- **Impact:** Plan acceptance “tsc exits 0” blocked by pre-existing noise only

**Total deviations:** 0 auto-fixed; 1 deferred pre-existing.

## Verification Results

| Check | Result |
|-------|--------|
| `npx vitest run src/matching/matchSummaries.test.ts` | PASS — 14 tests |
| Exports `summarizeQueryRule` / `summarizeHeaderRule` | PASS |
| Locked string `query.id 精确 = "42"` in tests | PASS |
| `matchingHelp.ts` unmodified / no summarizeQueryRule | PASS |
| `npx tsc -p tsconfig.app.json --noEmit` | FAIL — pre-existing EndpointDrawer.test.tsx only |

## Threat surface

Plain-string returns only (T-15-01 mitigate); no HTML assembly; no new packages.

## Known Stubs

None.

## Next

Ready for **15-02** (compact RuleListFields + PRESENT/ABSENT value hide/clear).

## Self-Check: PASSED

- FOUND: `mock-board-ui/src/matching/matchSummaries.ts`
- FOUND: `mock-board-ui/src/matching/matchSummaries.test.ts`
- FOUND: commits `9e5a58e`, `14d502f` (15-01)
- FOUND: locked exemplar `query.id 精确 = "42"` in test file
- FOUND: `summarizeQueryRule` count in matchingHelp.ts = 0

---
phase: 11-config-import-export
plan: 08
subsystem: ui
tags: [imex, react, ant-design, vitest, config-migration, replace-modal, D-09]

requires:
  - phase: 11-config-import-export
    provides: imex.ts client, ConfigMigrationPage stub, /migration route (11-07)
provides:
  - Full ConfigMigrationPage Export Card (multi-select, includeSettings, anonymize, download)
  - Full Import Card (upload/paste Tabs, MERGE/REPLACE, conflict preview, REPLACE Modal, success Alert)
  - Green Vitest for D-09 confirm word 替换
affects: [11-09]

tech-stack:
  added: []
  patterns:
    - "ConfigMigrationPage self-contained listEndpoints + METHOD_COLORS reuse (no EndpointTable toolbar)"
    - "REPLACE Modal: Input aria-label 确认词; OK disabled until trim === 替换; backup checkbox default on"
    - "Preview invalidate on strategy/document change; commit disabled until previewReady"

key-files:
  created: []
  modified:
    - mock-board-ui/src/components/ConfigMigrationPage.tsx
    - mock-board-ui/src/components/ConfigMigrationPage.test.tsx

key-decisions:
  - "Paste JSON via TextArea (no Monaco); fireEvent.change in Vitest to avoid userEvent `{` keyboard parse"
  - "Only D-09 Vitest unskipped in 11-08; Tabs/strategy/success/ProblemDetail/export-selected stay skipped for 11-09"

patterns-established:
  - "IMEX page: Export Card then Import Card; REPLACE uses danger Modal + confirm word UI-only (D-09)"
  - "Conflict Select defaults OVERWRITE (覆盖); Tags ID orange / PATH_METHOD gold"

requirements-completed: [IMEX-01, IMEX-02, IMEX-03, IMEX-05]

coverage:
  - id: D1
    description: Export Card — multi-select table, 包含全局设置, 保留 ID/匿名化, 导出全部/选中 download
    requirement: IMEX-01
    verification:
      - kind: other
        ref: "npx tsc --noEmit -p tsconfig.json (mock-board-ui)"
        status: pass
    human_judgment: true
    rationale: "Export interactive behaviors (empty selection, anonymize help) deferred to 11-09 Vitest unskip"
  - id: D2
    description: Import Tabs 上传文件/粘贴 JSON, MERGE/REPLACE, 导入全局设置, preview + conflict table
    requirement: IMEX-02
    verification:
      - kind: other
        ref: "npx tsc --noEmit -p tsconfig.json (mock-board-ui)"
        status: pass
    human_judgment: true
    rationale: "Tabs/strategy/success/ProblemDetail Vitest remain skipped until 11-09"
  - id: D3
    description: Conflict preview slim columns with default action 覆盖 (OVERWRITE)
    requirement: IMEX-03
    verification:
      - kind: other
        ref: "ConfigMigrationPage.tsx ACTION_OPTIONS default OVERWRITE"
        status: pass
    human_judgment: true
    rationale: "Conflict-table column Vitest deferred to 11-09"
  - id: D4
    description: REPLACE Modal keeps 确认替换 disabled until confirm word trim equals 替换 (D-09)
    requirement: IMEX-05
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/ConfigMigrationPage.test.tsx#requires confirm word 替换 before REPLACE strategy submit (D-09)"
        status: pass
    human_judgment: false
  - id: D5
    description: Success Alert 导入成功，配置已即时生效 with counts; stay on /migration (D-16)
    requirement: IMEX-05
    verification: []
    human_judgment: true
    rationale: "Success-summary Vitest explicitly deferred to 11-09"

duration: 18 min
completed: 2026-07-23
status: complete
---

# Phase 11 Plan 08: ConfigMigrationPage Export/Import UX Summary

**Full 配置迁移 page: Export Card + Import Card with REPLACE confirm-word Modal and green D-09 Vitest**

## Performance

- **Duration:** 18 min
- **Started:** 2026-07-23T15:47:19Z
- **Completed:** 2026-07-23T16:05:00Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments

- Export Card loads endpoints, row-selects, include-settings/anonymize, Blob download via `exportConfig`
- Import Card: upload/paste Tabs, MERGE/REPLACE, preview conflicts, REPLACE safety Modal (D-09/D-12), in-page success Alert (D-16)
- D-09 Vitest unskipped and green; five named stubs remain skipped for 11-09

## Task Commits

Each task was committed atomically:

1. **Task 1: Export Card — multi-select table + options + download** - `21001e3` (feat)
2. **Task 2 RED: D-09 failing Vitest** - `73605a8` (test)
3. **Task 2 GREEN: Import Card + REPLACE Modal** - `92b41a9` (feat)

**Plan metadata:** (docs commit follows)

## Files Created/Modified

- `mock-board-ui/src/components/ConfigMigrationPage.tsx` — full Export + Import UX per UI-SPEC
- `mock-board-ui/src/components/ConfigMigrationPage.test.tsx` — D-09 green; other Wave 0 titles skipped

## Decisions Made

- Vitest paste uses `fireEvent.change` because `userEvent.type` parses `{` as keyboard descriptors
- Only D-09 unskipped here per plan; remaining interactive suite is 11-09

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Ready for **11-09**: unskip remaining Vitest (Tabs, strategy, success summary, ProblemDetail Alert, export-selected empty) + Playwright journey

## Vitest coverage (this plan)

| Behavior | Status |
|----------|--------|
| REPLACE Modal disabled until confirm word `替换` (D-09) | **green** |
| Tabs / strategy radios / success summary / ProblemDetail / export-selected empty | skipped → 11-09 |

## Self-Check: PASSED

- [x] `ConfigMigrationPage.tsx` contains 确认词 / 替换 Modal / Export+Import Cards
- [x] `ConfigMigrationPage.test.tsx` asserts 替换; `npm test -- ConfigMigrationPage --run` exits 0 (1 passed, 5 skipped)
- [x] `npx tsc --noEmit -p tsconfig.json` clean
- [x] git log grep `11-08` returns task commits
- [x] Acceptance criteria for Tasks 1–2 verified

---
*Phase: 11-config-import-export*
*Completed: 2026-07-23*

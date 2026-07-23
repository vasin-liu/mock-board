---
phase: 11-config-import-export
plan: 07
subsystem: ui
tags: [imex, react, ant-design, tanstack, config-migration, downloadJson, ProblemDetail]

requires:
  - phase: 11-config-import-export
    provides: Backend POST /api/import-export export/preview/import + ProblemDetail errors[] (11-01..11-06)
provides:
  - api/imex.ts exportConfig, previewImport, commitImport, downloadJson + filename helpers
  - ConfigMigrationPage minimal shell (配置迁移)
  - App Menu/Route /migration with CloudSyncOutlined (D-13)
  - AppShell pathname / list refetch for LIVE freshness (D-16)
affects: [11-08, 11-09]

tech-stack:
  added: []
  patterns:
    - "imex.ts discriminated ok union + ProblemDetail code/errors[] parse (endpoints.ts analog)"
    - "Blob downloadJson + mock-board-export-/backup- YYYYMMDD-HHmmss local filenames"
    - "AppShell useEffect pathname === '/' refetch for post-import list freshness"

key-files:
  created:
    - mock-board-ui/src/api/imex.ts
    - mock-board-ui/src/components/ConfigMigrationPage.tsx
  modified:
    - mock-board-ui/src/App.tsx
    - mock-board-ui/src/App.smoke.test.tsx

key-decisions:
  - "Client imex.ts mirrors endpoints.ts Result union + ProblemDetail errors[] for IMEX-05"
  - "AppShell refetch on pathname === / for LIVE list after return from /migration (D-16)"

patterns-established:
  - "IMEX admin client: POST JSON only (D-14); no FormData"
  - "Nav order: 接口管理 → 配置迁移 → 调用日志 → 全局设置"

requirements-completed: [IMEX-04, IMEX-05]

coverage:
  - id: D1
    description: Frontend imex client POSTs export/preview/import and parses ProblemDetail errors[]
    requirement: IMEX-04
    verification:
      - kind: other
        ref: "npx tsc --noEmit -p tsconfig.json (mock-board-ui)"
        status: pass
    human_judgment: false
  - id: D2
    description: downloadJson + mock-board-export-/backup- timestamped filename helpers (D-12 prep)
    requirement: IMEX-04
    verification:
      - kind: other
        ref: "mock-board-ui/src/api/imex.ts#buildExportFilename"
        status: pass
    human_judgment: false
  - id: D3
    description: Menu shows 配置迁移 at /migration with CloudSyncOutlined between 接口管理 and 调用日志
    requirement: IMEX-04
    verification:
      - kind: automated_ui
        ref: "mock-board-ui/src/App.smoke.test.tsx#renders the admin page title and 配置迁移 nav"
        status: pass
    human_judgment: false
  - id: D4
    description: Navigating to / refetches endpoints so import success is visible (D-16 LIVE list)
    requirement: IMEX-05
    verification:
      - kind: other
        ref: "mock-board-ui/src/App.tsx pathname === '/' useEffect refetch"
        status: pass
    human_judgment: false

duration: 12 min
completed: 2026-07-23
status: complete
---

# Phase 11 Plan 07: UI client imex.ts + App nav /migration + list refetch Summary

**Admin SPA IMEX client (`exportConfig`/`previewImport`/`commitImport`/`downloadJson`) plus `/migration` 配置迁移 menu/route shell and home-list refetch for LIVE freshness**

## Performance

- **Duration:** 12 min
- **Started:** 2026-07-23T15:31:53Z
- **Completed:** 2026-07-23T15:43:30Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments

- Added `api/imex.ts` aligned with backend wire DTOs; ProblemDetail `code` + `errors[]` for IMEX-05 Alerts
- Blob `downloadJson` and `mock-board-export-` / `mock-board-backup-` local-clock filename helpers (D-12)
- Menu + Route `/migration` with `CloudSyncOutlined`; stub `ConfigMigrationPage` (full UI in 11-08)
- AppShell refetches endpoint list when `pathname === '/'` (D-16)

## Task Commits

Each task was committed atomically:

1. **Task 1: imex.ts API client + downloadJson** - `bfd2577` (feat)
2. **Task 2: App menu/route + stub page + home refetch** - `a91566a` (feat)

**Plan metadata:** (docs commit after this file)

## Files Created/Modified

- `mock-board-ui/src/api/imex.ts` - IMEX admin client + download helpers
- `mock-board-ui/src/components/ConfigMigrationPage.tsx` - minimal page shell
- `mock-board-ui/src/App.tsx` - nav, route, pathname refetch
- `mock-board-ui/src/App.smoke.test.tsx` - asserts 配置迁移 link

## Decisions Made

- Client mirrors `endpoints.ts` ok/error union and extends ProblemDetail with `errors[]` so 11-08 can map validation Alerts without new patterns
- List freshness via AppShell `pathname === '/'` refetch (simplest D-16 fix; EndpointTable untouched)

## Deviations from Plan

None - plan executed exactly as written.

**Total deviations:** 0 auto-fixed
**Impact on plan:** N/A

## Issues Encountered

None

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Ready for **11-08** full ConfigMigrationPage (export/import UI on the stub shell)
- Client + nav + list freshness unlocked; EndpointTable unchanged per plan

## Self-Check: PASSED

- key-files.created exist on disk
- `git log --grep=11-07` → `bfd2577`, `a91566a`
- Task acceptance criteria verified (tsc clean; App.smoke green; `/migration` + 配置迁移 + CloudSyncOutlined; EndpointTable untouched)
- Plan verification: tsc clean; App.smoke green

---
*Phase: 11-config-import-export*
*Completed: 2026-07-23*

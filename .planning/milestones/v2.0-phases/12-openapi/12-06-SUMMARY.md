---
phase: 12-openapi
plan: 06
subsystem: ui
tags: [openapi, spa-nav, api-client, spa-fallback, react-router]

requires:
  - phase: 12-openapi
    provides: POST /api/openapi/preview|import DTOs and backend commit path
  - phase: 11-config-import-export
    provides: imex.ts Result union pattern; AppShell pathname refetch; SpaFallback /migration
provides:
  - openapi.ts previewOpenApi + importOpenApi Result unions with ProblemDetail errors[]
  - App Menu「OpenAPI 导入」+ Route /openapi stub shell
  - SpaFallbackConfig /openapi → index.html deep-link forward
affects: [12-07, 12-08]

tech-stack:
  added: []
  patterns:
    - "openapi.ts mirrors imex.ts ok/false Result + parseProblemDetail (code, errors[])"
    - "Title-only OpenApiImportPage stub until 12-07 full wizard"
    - "SpaFallback view-controller parity for every client-only admin route"

key-files:
  created:
    - mock-board-ui/src/api/openapi.ts
    - mock-board-ui/src/components/OpenApiImportPage.tsx
  modified:
    - mock-board-ui/src/App.tsx
    - mock-board-ui/src/App.smoke.test.tsx
    - src/main/java/com/mockboard/config/SpaFallbackConfig.java

key-decisions:
  - "Stub OpenApiImportPage Title-only shell so Route compiles without shipping 12-07 UI"
  - "Keep AppShell refetch on pathname === / unchanged for D-04 list freshness after return from /openapi"

patterns-established:
  - "Admin API clients: discriminated Result union + shared parseProblemDetail for OAS_VALIDATION / PAYLOAD_TOO_LARGE"
  - "New SPA routes: Menu item + selectedKey + Route + SpaFallback forward together"

requirements-completed: [OAS-01, OAS-04]

coverage:
  - id: D1
    description: Typed openapi.ts client with preview/import paths and Result union + ProblemDetail errors[]
    requirement: OAS-01
    verification:
      - kind: other
        ref: "powershell Select-String openapi.ts /api/openapi/preview|/api/openapi/import + ok unions"
        status: pass
    human_judgment: false
  - id: D2
    description: Sidebar「OpenAPI 导入」with ApiOutlined after 配置迁移 routes to /openapi (D-01)
    requirement: OAS-01
    verification:
      - kind: unit
        ref: "mock-board-ui/src/App.smoke.test.tsx#renders the admin page title and 配置迁移 / OpenAPI 导入 nav"
        status: pass
    human_judgment: false
  - id: D3
    description: SpaFallback forwards /openapi to index.html for deep links
    requirement: OAS-01
    verification:
      - kind: other
        ref: "Select-String SpaFallbackConfig.java /openapi forward:/index.html"
        status: pass
    human_judgment: false
  - id: D4
    description: Returning to / still refetches endpoint list so imports appear (D-04)
    requirement: OAS-04
    verification:
      - kind: other
        ref: "App.tsx pathname === '/' refetch useEffect preserved (unchanged)"
        status: pass
    human_judgment: false

duration: 7min
completed: 2026-07-24
status: complete
---

# Phase 12 Plan 06: UI client + App nav /openapi + SpaFallback Summary

**Typed `openapi.ts` preview/import client plus App Menu「OpenAPI 导入」, `/openapi` stub route, and SpaFallback deep-link forward — unlocking 12-07 page work without building the full wizard yet.**

## Performance

- **Duration:** 7 min
- **Started:** 2026-07-24T23:16:13Z
- **Completed:** 2026-07-24T23:23:27Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments

- Added `openapi.ts` cloning imex Result union + `parseProblemDetail` for `/api/openapi/preview` and `/api/openapi/import`
- Wired Menu item (ApiOutlined, after 配置迁移), `selectedKey`, Route `/openapi` with Title-only stub page
- Extended `SpaFallbackConfig` with `/openapi` → `forward:/index.html`; App.smoke asserts「OpenAPI 导入」nav

## Task Commits

Each task was committed atomically:

1. **Task 1: openapi.ts client mirroring imex Result union** - `67f80dd` (feat)
2. **Task 2: App Menu/Route + SpaFallback + smoke mock** - `04140eb` (feat)

**Plan metadata:** (this commit)

## Files Created/Modified

- `mock-board-ui/src/api/openapi.ts` - previewOpenApi / importOpenApi + DTO types + ProblemDetail error mapping
- `mock-board-ui/src/components/OpenApiImportPage.tsx` - Title-only placeholder until 12-07
- `mock-board-ui/src/App.tsx` - Menu, selectedKey, Route for `/openapi`
- `mock-board-ui/src/App.smoke.test.tsx` - vi.mock openapi + nav assertion
- `src/main/java/com/mockboard/config/SpaFallbackConfig.java` - `/openapi` SPA forward

## Decisions Made

- Stub `OpenApiImportPage` as Title-only shell so App compiles and deep links work; full Tabs/Table wizard deferred to 12-07
- Left AppShell `pathname === '/'` refetch untouched (D-04) — no OpenAPI-page cache needed

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Client + nav + SpaFallback ready for `12-07` OpenApiImportPage (upload/paste → preview → select → import)
- Ready for 12-07

## Self-Check: PASSED

- `[ -f ]` key files: openapi.ts, OpenApiImportPage.tsx, App.tsx, App.smoke.test.tsx, SpaFallbackConfig.java present
- `git log --grep=12-06` → 67f80dd, 04140eb present
- Task 1 acceptance: preview/import paths + ok unions + parseProblemDetail code/errors — PASS
- Task 2 acceptance: App「OpenAPI 导入」+ SpaFallback `/openapi` + `npm test -- --run App.smoke` (1 passed) — PASS

---
*Phase: 12-openapi*
*Completed: 2026-07-24*

---
phase: 02-end-to-end-skeleton
plan: 06
subsystem: ui
tags: [react, antd, admin-ui, fetch, vitest]

requires:
  - phase: 02-end-to-end-skeleton
    plan: 05
    provides: "AntD ConfigProvider + App shell"
provides:
  - "Single-page admin UI: list, client-side search, create modal"
  - "fetch API client (listEndpoints + createEndpoint) with nested config POST shape"
  - "Vite dev proxy /api → :8080"
affects: [02-07]

tech-stack:
  added: ["@testing-library/user-event"]
  patterns:
    - "AntD motion disabled in tests (theme.token.motion: false)"
    - "App.tsx imports antd App as AntApp to avoid shadowing default export"

key-files:
  created:
    - mock-board-ui/src/api/endpoints.ts
    - mock-board-ui/src/components/EndpointTable.tsx
    - mock-board-ui/src/components/CreateEndpointModal.tsx
    - mock-board-ui/src/components/EndpointTable.test.tsx
    - mock-board-ui/src/components/CreateEndpointModal.test.tsx
  modified:
    - mock-board-ui/src/App.tsx
    - mock-board-ui/src/App.smoke.test.tsx
    - mock-board-ui/vite.config.ts
    - mock-board-ui/vitest.config.ts
    - mock-board-ui/src/test-setup.ts
    - mock-board-ui/package.json

key-decisions:
  - "Native fetch (no TanStack/axios) per RESEARCH deferral"
  - "Vitest: 30s timeout + fileParallelism false for AntD-heavy suites"

patterns-established:
  - "Refetch-after-create LIVE-01 UX (no optimistic insert)"

requirements-completed: [EP-01, EP-04, LIVE-01]

duration: 45min
completed: 2026-06-23
---

# Phase 2 Plan 06: Admin UI Summary

**Single-page admin console with AntD Table + search, Form-in-Modal create flow, fetch API client, and component tests — all 11 Vitest tests green.**

## Performance

- **Duration:** ~45 min
- **Tasks:** 3
- **Files modified:** 11

## Accomplishments
- `api/endpoints.ts`: `listEndpoints` + `createEndpoint` with nested `config` POST body and 201/409 branching.
- `EndpointTable`: client-side method/path filter (D-06), method Tag colors, Chinese empty states.
- `CreateEndpointModal`: validation, 409 duplicate handling, success refetch callback.
- `App.tsx`: hosts list state, loading/error handling, `Mock 接口管理` layout.
- Vite proxy `/api` → `localhost:8080`; test-setup adds `matchMedia` + `ResizeObserver` mocks.

## Task Commits

1. **Tasks 1–3: API client, table, modal, App host, tests** - (pending commit)

## Deviations from Plan

- Test harness: AntD renders OK button as `保 存` (spaced) — tests use `/保\s*存/` matcher.
- JSON body input in tests uses `fireEvent.change` (userEvent cannot type `{` literals).
- Vitest config extended with `testTimeout: 30_000` and `fileParallelism: false` (not in plan; required for stable AntD tests).

## Issues Encountered

- Default export `App` shadowed antd `App.useApp()` — fixed via `AntApp` import alias.
- AntD modal close animation left dialog in DOM — assert `not.toBeVisible()` + disable motion in tests.

## Next Phase Readiness
- UI ready for Playwright E2E (02-07) once backend create + live reload (02-04) lands.

---
*Phase: 02-end-to-end-skeleton*
*Completed: 2026-06-23*

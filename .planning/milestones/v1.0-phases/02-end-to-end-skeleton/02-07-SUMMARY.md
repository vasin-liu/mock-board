---
phase: 02-end-to-end-skeleton
plan: 07
subsystem: e2e
tags: [playwright, e2e, live-reload, ui-spec]

requires:
  - phase: 02-end-to-end-skeleton
    plan: 04
    provides: "create → live reload backend loop"
  - phase: 02-end-to-end-skeleton
    plan: 06
    provides: "admin UI"
provides:
  - "Playwright create-call.spec.ts — full UI → mock.port loop"
  - "playwright.config.ts webServer on dedicated ports 18080/18081 + Vite 15173"
affects: []

tech-stack:
  added: []
  patterns:
    - "E2E uses isolated ports (18080/18081/15173) to avoid stale dev servers"
    - "VITE_API_PROXY env for Vite /api proxy target in E2E"

key-files:
  created:
    - mock-board-ui/e2e/create-call.spec.ts
  modified:
    - mock-board-ui/playwright.config.ts
    - mock-board-ui/vite.config.ts
    - mock-board-ui/package.json

key-decisions:
  - "reuseExistingServer: false for E2E webServers (deterministic fresh stack)"
  - "Explicit GET Select interaction in E2E (AntD Form initialValues quirk in real browsers)"

patterns-established:
  - "npm run test:e2e → playwright test"

requirements-completed: [EP-01, EP-04, RESP-04, LIVE-01]

duration: 35min
completed: 2026-06-23
---

# Phase 2 Plan 07: Playwright E2E + UI sign-off Summary

**Automated Playwright spec proves the create → call → assert loop across admin UI and mock.port; human UI-SPEC sign-off pending.**

## Performance

- **Duration:** ~35 min
- **Tasks:** 1 automated (+ 1 human checkpoint pending)
- **Files modified:** 4

## Accomplishments
- `e2e/create-call.spec.ts`: opens admin page, creates endpoint via modal, asserts 201 + toast + table row, GET on mock.port returns configured body.
- `playwright.config.ts`: dual `webServer` (Spring Boot + Vite dev) on ports **18080/18081/15173** with `reuseExistingServer: false`.
- `vite.config.ts`: `VITE_API_PROXY` override for E2E proxy target.
- `npm run test:e2e` script added.
- `npx playwright test e2e/create-call.spec.ts` — **GREEN** (~49s).

## Task Commits

1. **Task 1: Playwright E2E** - (pending commit)

## Deviations from Plan

- Default ports 8080/8081 replaced with **18080/18081/15173** in E2E to avoid reusing stale local dev processes (root cause of initial 404).
- E2E explicitly selects **GET** in the method combobox (Form `initialValues` not registered until interaction in real Chromium).
- Table row assertion uses search filter (pagination hid new rows on page 2).

## Issues Encountered

- Stale process on 8080 returned 404 for `/api/endpoints` when `reuseExistingServer` was true.
- AntD method Select validation blocked submit until GET was explicitly chosen.

## Human Checkpoint (pending)

Per 02-07 Task 2 — visual + interaction sign-off against `02-UI-SPEC.md`. Resume signal: **"approved"** or describe discrepancies.

---
*Phase: 02-end-to-end-skeleton*
*Completed: 2026-06-23 (automated); human sign-off pending*

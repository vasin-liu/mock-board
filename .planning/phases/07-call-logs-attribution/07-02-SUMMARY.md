---
phase: 07-call-logs-attribution
plan: 02
subsystem: ui
tags: [call-logs, attribution, filters, e2e]
requires:
  - phase: 07-call-logs-attribution
    provides: admin GET/DELETE /api/logs and dispatch logging
provides:
  - /logs route with CallLogsPage (paginated table, filters, expand panel)
  - api/logs.ts client with 0-based page mapping
  - EndpointTable 查看日志 deep link
  - Playwright E2E mock call → logs → expand journey
tech-stack:
  added: []
  patterns: [server-side pagination, accordion row expand, double Modal.confirm]
key-files:
  created:
    - mock-board-ui/src/api/logs.ts
    - mock-board-ui/src/components/CallLogsPage.tsx
    - mock-board-ui/src/components/CallLogsPage.test.tsx
    - mock-board-ui/e2e/logs.spec.ts
  modified:
    - mock-board-ui/src/App.tsx
    - mock-board-ui/src/components/EndpointTable.tsx
    - mock-board-ui/src/components/EndpointTable.test.tsx
requirements-completed: [LOG-01, LOG-02, LOG-03]
completed: 2026-07-01
---

# Plan 07-02 Summary

**Frontend vertical slice: CallLogsPage with server filters, expandable attribution, endpoint deep link, and E2E journey.**

## Accomplishments

- Added `api/logs.ts` with typed `listLogs` / `clearLogs` and Ant Design 1-based → Spring 0-based page conversion
- Built `CallLogsPage` per approved UI-SPEC: filters, server pagination, outcome/status tags, accordion expand with Stage 1/2 sections, manual 刷新 only, double-confirm 清空全部
- Wired `/logs` nav item and route in `App.tsx` (D-20)
- Added `查看日志` link in `EndpointTable` actions column with `/logs?endpointId=` target (D-21)
- RTL tests cover filters, expand, refresh, double confirm, and deep-link prefill
- Playwright `e2e/logs.spec.ts` covers mock call → logs page → expand attribution and deep link navigation

## Tests

- `CallLogsPage.test.tsx` — table render, URL endpointId prefill, filter refetch, expand sections, refresh, no polling, double confirm, no body display
- `EndpointTable.test.tsx` — 查看日志 link target
- `e2e/logs.spec.ts` — happy path + deep link (requires dev stack)

## Deviations

- Attribution expand panel renders backend `List<String>` rule summaries (not structured rule objects) matching 07-01 API shape
- Deep link E2E uses first matching endpoint in list when searching `/users` path pattern

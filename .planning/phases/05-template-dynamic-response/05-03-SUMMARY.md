---
phase: 05-template-dynamic-response
plan: 03
subsystem: ui
tags: [monaco, handlebars, playwright, endpoint-drawer]
requires:
  - phase: 05-template-dynamic-response
    provides: 05-02 backend template API
provides:
  - Admin UI template editor with lazy Monaco and helper cheat-sheet
  - responseBodyMode form field distinct from matching bodyMode (SP-12)
  - Playwright D-46..D-48 journeys
tech-stack:
  added: ["@monaco-editor/react 4.7.0"]
  patterns: [lazy Monaco D-31, responseBodyMode SP-12 mapping]
key-files:
  created:
    - mock-board-ui/src/components/TemplateBodyEditor.tsx
    - mock-board-ui/src/components/TemplateHelperCheatSheet.tsx
    - mock-board-ui/e2e/templates.spec.ts
  modified:
    - mock-board-ui/src/components/EndpointDrawer.tsx
    - mock-board-ui/src/api/endpoints.ts
    - mock-board-ui/e2e/helpers/endpoint.ts
key-decisions:
  - "Form field responseBodyMode maps to API bodyMode; matching bodyMode unchanged (SP-12)"
  - "E2E Monaco input via keyboard.insertText so Form onChange fires"
requirements-completed: [DYN-01, DYN-02]
completed: 2026-06-29
---

# Plan 05-03 Summary

**Operators configure template branches from the drawer: Segmented static/模板, lazy Monaco editor, collapsible helper 速查, geekblue sidebar tag.**

## Accomplishments

- `TemplateBodyEditor` lazy-loads `@monaco-editor/react` on first template-mode entry
- `EndpointDrawer` uses `responseBodyMode` (not matching `bodyMode`) with `buildBranchPayload` → API `bodyMode`
- Copy-branch inherits source `responseBodyMode`; save 400 surfaces branch field error + toast
- Seven Playwright journeys: query echo, faker, urlParam, live edit, Monaco visible, invalid blocked, static regression

## Tests

- `TemplateBodyEditor.test.tsx`, `EndpointDrawer.test.tsx` (template mode, copy inherit, payload mapping)
- `e2e/templates.spec.ts` (all scenarios green)
- `e2e/branches.spec.ts` regression pass

## Human UI-SPEC sign-off (manual)

- Monaco syntax highlight for Handlebars
- Cheat-sheet layout and collapsed default state

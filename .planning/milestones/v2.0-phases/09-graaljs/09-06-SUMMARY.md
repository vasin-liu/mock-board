---
phase: 09-graaljs
plan: 06
subsystem: ui
tags: [react, monaco, graaljs, admin-ui, call-logs]

requires: [09-04, 09-05]
provides:
  - ResponseBodyEditor with handlebars/javascript Monaco language switch (D-27)
  - EndpointDrawer three-way Segmented static/template/script (D-26, DYN-07)
  - ScriptApiCheatSheet collapsible panel with async warning (D-29)
  - Orange sidebar 脚本 Tag (D-28)
  - applyDynamicSaveError for script compile 400 (D-19)
  - CallLogsPage dynamicRenderFailed + kind/message/stack display (D-18)
affects: [09-07]

tech-stack:
  added: []
  patterns:
    - "Single lazy @monaco-editor/react chunk shared by template and script modes"
    - "Monaco stays mounted when switching template↔script; unmount only for static"
    - "Call log UI uses dynamicRenderFailed replacing templateRenderFailed"

key-files:
  created:
    - mock-board-ui/src/components/ResponseBodyEditor.tsx
    - mock-board-ui/src/components/ResponseBodyEditor.test.tsx
    - mock-board-ui/src/components/ScriptApiCheatSheet.tsx
  modified:
    - mock-board-ui/src/components/TemplateBodyEditor.tsx
    - mock-board-ui/src/components/EndpointDrawer.tsx
    - mock-board-ui/src/components/EndpointDrawer.test.tsx
    - mock-board-ui/src/components/CallLogsPage.tsx
    - mock-board-ui/src/components/CallLogsPage.test.tsx
    - mock-board-ui/src/api/endpoints.ts
    - mock-board-ui/src/api/logs.ts

key-decisions:
  - "TemplateBodyEditor retained as thin handlebars wrapper over ResponseBodyEditor for backward compat"
  - "Segmented data-testid on component directly — wrapper div breaks Form.Item value binding"

patterns-established:
  - "applyDynamicSaveError branches toast/field message by responseBodyMode script vs template"

requirements-completed: [DYN-07]

coverage:
  - id: L1
    description: "ResponseBodyEditor language switch with single lazy Monaco chunk"
    requirement: DYN-07
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/ResponseBodyEditor.test.tsx"
        status: pass
    human_judgment: false
  - id: L2
    description: "EndpointDrawer script mode Segmented, cheat sheet, sidebar tag, save errors"
    requirement: DYN-07
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/EndpointDrawer.test.tsx"
        status: pass
    human_judgment: false
  - id: L3
    description: "CallLogsPage dynamic render failure summary and expand panel"
    requirement: DYN-07
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/CallLogsPage.test.tsx"
        status: pass
    human_judgment: false
  - id: L4
    description: "Monaco JS syntax highlighting in script mode"
    requirement: DYN-07
    verification: []
    human_judgment: true
    rationale: "Visual Monaco grammar/highlighting — manual spot-check per 09-UI-SPEC"

duration: 45min
completed: 2026-07-08
status: complete
---

# Plan 09-06 Summary: Admin UI Script Response Mode

## What was built

Delivered admin UI for GraalJS script response branches (DYN-07): three-way body type control, Monaco JS editor, API cheat sheet, save-time script errors, and generalized call-log failure display.

- **ResponseBodyEditor** — shared lazy Monaco with `language: handlebars | javascript`; TemplateBodyEditor wraps for backward compat.
- **EndpointDrawer** — Segmented `静态/模板/脚本`, ScriptApiCheatSheet, mode helper lines, orange `脚本` sidebar Tag, `applyDynamicSaveError` with toast `无法保存：存在脚本错误`.
- **CallLogsPage** — `dynamicRenderFailed` + `renderFailureKind` Tags; expand panel `失败类型`/`失败原因`; optional stack Collapse.
- **api/endpoints.ts** — `ResponseBodyMode` includes `script`.
- **api/logs.ts** — replaces `templateRenderFailed` with dynamic render failure fields.

## Deviations

1. **E2E helpers not updated** — `e2e/helpers/endpoint.ts` `setResponseBodyMode`/`fillScriptBody` deferred (listed in UI-SPEC file mapping but out of 09-06 plan `files_modified`).
2. **Segmented wrapper** — Initial `div` wrapper around Segmented broke Form binding; fixed by placing `data-testid` on Segmented directly.

## Test Results

```
cd mock-board-ui && npm test -- ResponseBodyEditor EndpointDrawer CallLogsPage
→ 3 files, 42 tests PASS
```

## Commits

- `f923e06` feat(09-06): add ResponseBodyEditor with handlebars/javascript Monaco
- `9aeebb7` feat(09-06): EndpointDrawer script mode with cheat sheet and save errors
- `1332d41` feat(09-06): CallLogsPage dynamic render failure display

## Self-Check: PASSED

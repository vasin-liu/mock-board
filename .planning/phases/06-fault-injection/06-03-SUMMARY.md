---
phase: 06-fault-injection
plan: 03
subsystem: ui
tags: [fault-injection, delay-ui, endpoint-drawer, vitest]
requires:
  - phase: 06-fault-injection
    plan: 01
    provides: delayMs backend field and async dispatch
  - phase: 06-fault-injection
    plan: 02
    provides: FAULT-02 overlay semantics (delay + non-2xx)
provides:
  - EndpointDrawer delayMs input with presets 500/1000/3000 and clear
  - Orange sidebar tag「延迟 Nms」when delay configured
  - Payload omit delayMs when cleared; copy-branch inherits delayMs
tech-stack:
  added: []
  patterns: [InputNumber + Form validator (no silent clamp), conditional payload field]
key-files:
  created: []
  modified:
    - mock-board-ui/src/components/EndpointDrawer.tsx
    - mock-board-ui/src/components/EndpointDrawer.test.tsx
    - mock-board-ui/src/api/endpoints.ts
requirements-completed: [FAULT-01, FAULT-02]
completed: 2026-06-30
---

# Plan 06-03 Summary

**Frontend vertical slice: per-branch `delayMs` editing in EndpointDrawer with presets, validation, sidebar tag, and Vitest regression.**

## Accomplishments

- Added **响应延迟 (ms)** field in branch **响应配置** with presets 500/1000/3000 and **清除延迟** (D-23–D-25)
- Sidebar shows orange **延迟 Nms** tag only when `delayMs` is set (D-26)
- `buildBranchPayload` omits `delayMs` when cleared; `branchToForm` echoes GET values (D-20)
- Copy-branch inherits `delayMs` via `structuredClone` (D-18)
- No soft-warning when delay + status 500 combined (D-15); status/body workflow unchanged (D-07, D-08)

## Tests added

| Test | Covers |
|------|--------|
| `renders delay field with label, presets, and clear in create mode` | D-23–D-25 UI copy |
| `preset 500 sets delay value and shows orange sidebar tag` | D-26 tag |
| `preset 1000 and 3000 update delay input` | Preset interactions |
| `clear delay removes value and sidebar tag` | D-24 clear |
| `includes delayMs in POST payload when set` | Create payload |
| `omits delayMs from POST payload when cleared` | D-20 omit |
| `blocks save when delay is below minimum` | D-21 min validation |
| `blocks save when delay exceeds maximum` | D-21 max validation |
| `loads delayMs from getEndpoint in edit mode` | Edit echo |
| `copyBranchInheritsDelayMs` | D-18 copy |
| `does not show warning when delay and status 500 are combined` | D-15 |

## Verification

```
cd mock-board-ui && npm test -- EndpointDrawer.test.tsx → exit 0 (21 passed)
```

## Deviations

- `InputNumber` omits `min`/`max` props — Form validator enforces 1–60000 without silent clamp (D-21 precedence over UI-SPEC InputNumber bounds)
- `types/endpoint.ts` not created; `delayMs` added to existing `api/endpoints.ts` `ResponseBranch` type

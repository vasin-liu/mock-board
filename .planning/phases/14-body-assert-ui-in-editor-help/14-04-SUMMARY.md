---
phase: 14-body-assert-ui-in-editor-help
plan: 04
subsystem: ui
tags: [react, antd, vitest, endpoint-drawer, json-assert]

requires:
  - phase: 14-body-assert-ui-in-editor-help
    provides: MatchingRuleFields bodyTier/asserts + buildBodyRule/bodyRuleToForm (14-02); help Collapse (14-03)
provides:
  - EndpointDrawer JSON_ASSERT load/save round-trip (D-13 / BODY-01)
  - path_assert client save guard when no valid assert paths
  - Vitest JSON_ASSERT drawer cases + host-stable vitest pool defaults
affects:
  - Phase 14 verification
  - Phase 15 QH polish (drawer patterns unchanged)

tech-stack:
  added: []
  patterns:
    - branchToForm spreads bodyRuleToForm; buildBranchPayload uses four-arg buildBodyRule
    - path_assert submit guard before create/update

key-files:
  created: []
  modified:
    - mock-board-ui/src/components/EndpointDrawer.tsx
    - mock-board-ui/src/components/EndpointDrawer.test.tsx
    - mock-board-ui/vitest.config.ts

key-decisions:
  - "Client guard blocks path_assert save with empty paths; server ASSERT_VALIDATION remains toast-only"
  - "Vitest pool threads maxWorkers=1 isolate=false to avoid worker handoff timeouts after heavy EndpointDrawer imports"

patterns-established:
  - "EndpointDrawer BranchFormValues carries bodyTier/bodyAsserts through load/save"
  - "JSON_ASSERT Vitest describe under EndpointDrawer.test.tsx"

requirements-completed: [BODY-01]

coverage:
  - id: D1
    description: "Edit JSON_ASSERT endpoint loads path_assert tier + asserts (D-13)"
    requirement: BODY-01
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/EndpointDrawer.test.tsx#JSON_ASSERT"
        status: pass
    human_judgment: false
  - id: D2
    description: "Save path_assert emits bodyRule type JSON_ASSERT with asserts[] (D-02/D-13)"
    requirement: BODY-01
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/EndpointDrawer.test.tsx#JSON_ASSERT"
        status: pass
    human_judgment: false
  - id: D3
    description: "Legacy JSON_PATH loads whole tier without auto-convert (D-08)"
    requirement: BODY-01
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/EndpointDrawer.test.tsx#JSON_ASSERT"
        status: pass
    human_judgment: false

duration: 35min
completed: 2026-07-30
status: complete
---

# Phase 14 Plan 04: EndpointDrawer JSON_ASSERT load/save Summary

## What shipped

- `BranchFormValues` already carried `bodyTier`/`bodyAsserts` from 14-02; this plan added a **path_assert save guard** when no assert has a non-blank path (UI-SPEC).
- Vitest: `JSON_ASSERT (14-04)` — load/save round-trip + legacy `JSON_PATH` stays whole tier (no auto-convert).
- `vitest.config.ts`: `pool: threads`, `maxWorkers: 1`, `isolate: false` for reliable full-suite runs on this host (worker handoff timeouts after heavy Drawer imports).

## Verification

| Check | Result |
|-------|--------|
| `tsc -p tsconfig.app.json --noEmit` | pass |
| `vitest … EndpointDrawer.test.tsx -t JSON_ASSERT` | 2/2 pass |
| Full suite earlier run | 112 passed; ConfigMigrationPage worker timeout flake → 8/8 alone |

## Commits

- `e357129` — feat(14-04): wire EndpointDrawer path_assert save guard
- `93e29d4` — feat(14-04): add JSON_ASSERT EndpointDrawer load/save Vitest

## Notes

Phase 14 plans 01–04 complete. Ready for phase verification.

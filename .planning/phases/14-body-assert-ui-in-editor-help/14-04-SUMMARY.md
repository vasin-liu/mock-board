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
  - "Vitest pool threads maxWorkers=1 + teardownTimeout/hookTimeout (not isolate:false) for host worker stability"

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
  - id: D4
    description: "Full frontend Vitest suite green (wave/phase gate)"
    requirement: BODY-01
    verification:
      - kind: unit
        ref: "mock-board-ui npm test → 13 files / 120 tests"
        status: pass
    human_judgment: false

duration: 65min
completed: 2026-07-30
status: complete
---

# Phase 14 Plan 04: EndpointDrawer JSON_ASSERT load/save Summary

**EndpointDrawer load/save round-trips JSON_ASSERT asserts through bodyTier/bodyAsserts (D-13 / BODY-01), with a path_assert empty-path save guard and host-stable Vitest pool settings.**

## Performance

- **Duration:** 65 min
- **Started:** 2026-07-30T01:33:46Z
- **Completed:** 2026-07-30T02:38:00Z
- **Tasks:** 2/2
- **Files modified:** 3

## Accomplishments

- Confirmed `BranchFormValues` / `branchToForm` / `buildBranchPayload` / `createDefaultBranch` already wired for `bodyTier`/`bodyAsserts` from 14-02 (four-arg `buildBodyRule`).
- Added client save guard: path_assert with no non-blank assert path → `路径断言模式下至少添加一条有效断言（路径不能为空）` (UI-SPEC); server ASSERT_VALIDATION still toast-only.
- Vitest `JSON_ASSERT (14-04)`: edit load shows path_assert tier + assert list; save emits `{ type: JSON_ASSERT, asserts }` without `value`/`semanticMode`; legacy JSON_PATH stays whole + Alert without auto-convert (D-08).
- `vitest.config.ts`: `pool: threads`, `maxWorkers: 1`, `teardownTimeout: 120_000`, `hookTimeout: 60_000` — full suite **120/120** green. (`isolate: false` rejected: caused 4 cross-file pollution failures.)

## Task Commits

| Task | Commit | Message |
|------|--------|---------|
| 1 | `e357129` | feat(14-04): wire EndpointDrawer path_assert save guard |
| 2 | `93e29d4` | feat(14-04): add JSON_ASSERT EndpointDrawer load/save Vitest |
| 2b | `c592657` | test(14-04): JSON_ASSERT EndpointDrawer round-trip + suite pool fix |

## Verification

| Check | Result |
|-------|--------|
| `tsc -p tsconfig.app.json --noEmit` | pass |
| `vitest … EndpointDrawer.test.tsx -t JSON_ASSERT` | 2/2 pass |
| `npm test` (full suite) | 13 files / 120 tests pass |

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Vitest worker handoff timeout on full suite**
- **Found during:** Task 2 suite gate
- **Issue:** After heavy EndpointDrawer import, next file (`ConfigMigrationPage`) failed with `Timeout waiting for worker to respond` (112 tests had already passed).
- **Fix:** Keep `maxWorkers: 1` + raise `teardownTimeout`/`hookTimeout`. Tried `isolate: false` first — broke 4 unrelated tests via pollution; reverted.
- **Files modified:** `mock-board-ui/vitest.config.ts`
- **Commit:** `c592657`

**Total deviations:** 1 auto-fixed. **Impact:** Suite gate reliable without weakening test isolation.

## Known Stubs

None.

## Self-Check: PASSED

- FOUND: `mock-board-ui/src/components/EndpointDrawer.tsx` (bodyAsserts + path_assert guard)
- FOUND: `mock-board-ui/src/components/EndpointDrawer.test.tsx` (JSON_ASSERT describe)
- FOUND: commits `e357129`, `93e29d4`, `c592657`

## Notes

Phase 14 plans 01–04 complete. Ready for phase verification (parent owns `/gsd-verify-work`).

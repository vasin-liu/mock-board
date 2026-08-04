---
phase: 17-matching-studio-drawer-ia
plan: 02
subsystem: ui
tags: [antd-tabs, endpoint-drawer, matching-studio, fault-alert, matchingrulefields]

requires:
  - phase: 17-matching-studio-drawer-ia
    provides: Studio Tabs chrome + sticky identity + Empty try-match stub (17-01)
provides:
  - Matching tab hosts MatchingRuleFields only (D-04/D-06)
  - Responses tab owns status/CT/headers/body + muted fault reminder (D-05)
  - Faults tab owns faultMode/delay + 响应-aware FAULT_ALERT_MESSAGE (D-05)
affects:
  - 17-03 TryMatchPanel shell + EndpointDrawer.test tab-click migration

tech-stack:
  added: []
  patterns:
    - "In-place Tabs children for Matching/Responses/Faults — no Response/Fault section modules"
    - "Primary FAULT_ALERT on 故障 + muted Typography.Text reminder on 响应 when faultMode set"

key-files:
  created: []
  modified:
    - mock-board-ui/src/components/EndpointDrawer.tsx

key-decisions:
  - "Reworded FAULT_ALERT_MESSAGE to reference 「响应」页签 (not 「下方」)"
  - "Muted FAULT_RESPONSE_REMINDER on Responses when faultMode set"
  - "MatchingRuleFields compose-only — file untouched"

patterns-established:
  - "Pattern: D-04 field ownership per studio tab via in-place Tabs children"
  - "Pattern: D-05 Alert continuity — warning on 故障 + secondary on 响应"

requirements-completed: [STUDIO-01, STUDIO-02]

coverage:
  - id: D1
    description: Matching tab hosts MatchingRuleFields only; mappers untouched
    requirement: STUDIO-02
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/MatchingRuleFields.test.tsx"
        status: pass
      - kind: other
        ref: "MatchingRuleFields.tsx unmodified (git status)"
        status: pass
    human_judgment: false
  - id: D2
    description: Responses owns status/CT/headers/body; muted reminder when faultMode set
    requirement: STUDIO-02
    verification:
      - kind: other
        ref: "npx tsc -p tsconfig.app.json --noEmit"
        status: pass
      - kind: other
        ref: "EndpointDrawer.tsx FAULT_RESPONSE_REMINDER + responses tab fields"
        status: pass
    human_judgment: false
  - id: D3
    description: Faults owns fault+delay; FAULT_ALERT references 响应 tab
    requirement: STUDIO-02
    verification:
      - kind: other
        ref: "npx tsc -p tsconfig.app.json --noEmit"
        status: pass
      - kind: unit
        ref: "mock-board-ui/src/components/MatchingRuleFields.test.tsx"
        status: pass
    human_judgment: false

duration: 10min
completed: 2026-07-30
status: complete
---

# Phase 17 Plan 02: Split Matching/Responses/Faults Summary

Matching / Responses / Faults field ownership split into studio Tabs panes with MatchingRuleFields compose-only under 匹配 and 响应-aware fault Alert continuity (STUDIO-02 / D-04…D-07).

## Performance

- **Duration:** 10 min
- **Started:** 2026-07-30T23:57:33Z
- **Completed:** 2026-07-31T00:06:45Z
- **Tasks:** 2/2
- **Files modified:** 1

## Accomplishments

- Matching tab children are `MatchingRuleFields` only (`prefix=['responses', branchIndex]`, `disabled=branch.isDefault`); omitted outer「匹配条件」H5
- Responses tab owns statusCode/presets, contentType, headers Form.List, responseBodyMode, body editors; muted `FAULT_RESPONSE_REMINDER` when `faultMode` set
- Faults tab owns faultMode/help/timeout/malformed, warning `FAULT_ALERT_MESSAGE` (reworded for「响应」页签), delayMs + presets + 清除延迟
- `MatchingRuleFields.tsx` untouched; no TryMatchPanel / ResponseSection / FaultSection modules; try-match Empty stub preserved

## Task Commits

1. **Task 1 + Task 2: Field ownership split + Alert reword** - `d20c88d` (feat)

**Plan metadata:** `ed9cfa0` (docs: complete plan)

## Files Created/Modified

- `mock-board-ui/src/components/EndpointDrawer.tsx` — D-04 tab ownership; D-05 Alert + muted reminder; FAULT_ALERT_MESSAGE / FAULT_RESPONSE_REMINDER

## Decisions Made

- In-place Tabs children only (LOCKED research) — no mapper-owning section extracts
- Primary warning Alert stays on 故障; secondary muted reminder on 响应
- FAULT_ALERT_MESSAGE references「响应」页签 instead of「下方」while preserving meaning

## Deviations from Plan

None - plan executed exactly as written.

**Total deviations:** 0 auto-fixed. **Impact:** none.

## Known Stubs

| File | Stub | Reason |
|------|------|--------|
| `EndpointDrawer.tsx` 试匹配 tab | Ant Design Empty + 「即将提供」 | Plan 03 owns TryMatchPanel.tsx (D-08) |

## Issues Encountered

None

## Next Phase Readiness

Ready for **17-03** (TryMatchPanel shell + EndpointDrawer.test tab-click migration / D-10). Do not start Phase 18 until Phase 17 completes.

## Verification Results

| Check | Result |
|-------|--------|
| `npx vitest run … MatchingRuleFields.test.tsx` | PASS (26) |
| `npx tsc -p tsconfig.app.json --noEmit` | PASS |
| MatchingRuleFields.tsx unmodified | PASS |
| No TryMatchPanel.tsx | PASS |
| No Response/Fault section modules | PASS |
| ScriptSandboxIT / RequestLogIT / BranchDispatchIT untouched by this commit | PASS |

## Self-Check: PASSED

- SUMMARY exists on disk
- Production commit `d20c88d` present (`feat(17-02)`)
- Key file `EndpointDrawer.tsx` present with MatchingRuleFields under matching tab

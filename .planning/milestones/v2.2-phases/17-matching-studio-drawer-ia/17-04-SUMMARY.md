---
phase: 17-matching-studio-drawer-ia
plan: 04
subsystem: testing
tags: [openStudioTab, endpoint-drawer, vitest, matching-studio, D-10, gap-closure]

requires:
  - phase: 17-matching-studio-drawer-ia
    provides: TryMatchPanel shell + openStudioTab scaffold + STUDIO D-10 gates (17-03)
provides:
  - Stable openStudioTab via visible matching-studio-tabs + fireEvent tab button
  - Create-mode delayMs smoke green under extended timeout (D-10)
  - Phase 17 Vitest gate 67/67 + tsc clean
affects:
  - Phase 17 verification / UAT human UI-SPEC
  - Phase 18 try-match wiring (harness unchanged for product API)

tech-stack:
  added: []
  patterns:
    - "openStudioTab: resolve visible matching-studio-tabs, fireEvent Ant .ant-tabs-tab-btn"
    - "studioTab reset only when selectedBranchIndex actually changes (prevBranchIndexRef)"

key-files:
  created: []
  modified:
    - mock-board-ui/src/components/EndpointDrawer.test.tsx
    - mock-board-ui/src/components/EndpointDrawer.tsx

key-decisions:
  - "Prefer fireEvent on scoped studio tab chrome over userEvent.getByRole('tab') — latter hangs in create-mode 故障"
  - "Create-mode delay smoke uses pure fireEvent + 120s testTimeout for Ant Design timer drain"
  - "Minimal product guard: skip setStudioTab('matching') when branch index unchanged"

patterns-established:
  - "Pattern: visibleStudioTabs + studioTabChrome before studio nav clicks"
  - "Pattern: ConfigProvider wave={{ disabled: true }} alongside motion: false in drawer tests"

requirements-completed: [STUDIO-01, STUDIO-02, STUDIO-03]

duration: 180min
completed: 2026-07-31
---

# Phase 17: Plan 04 Summary — Stabilize openStudioTab (D-10)

**Closed the D-10 verification gap: create-mode 故障 / delayMs suites finish under Vitest, gate 67/67 green.**

## Performance

- **Duration:** ~3h (diagnosis + harness iterations + full gate)
- **Started:** 2026-07-31T03:15:00Z
- **Completed:** 2026-07-31T05:47:00Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments

- Stabilized `openStudioTab` to click the interactive Ant tab button inside the visible (non-aria-hidden) `matching-studio-tabs` root via `fireEvent`
- Restored create-mode delayMs smoke (label / presets / clear / extra copy) without greenwashing
- Full Phase 17 Vitest gate **67 passed / 0 failed**; `tsc -p tsconfig.app.json --noEmit` EXIT 0
- MatchingRuleFields.tsx unmodified; no Phase 18 try-match API scope

## Task Commits

1. **Task 1+2: Stabilize openStudioTab + D-10 gate** - `39d6770` (fix)

**Plan metadata:** (this SUMMARY commit)

## Files Created/Modified

- `mock-board-ui/src/components/EndpointDrawer.test.tsx` — `visibleStudioTabs` / `studioTabChrome` / fireEvent `openStudioTab`; create-mode delay smoke; `wave={{ disabled: true }}`
- `mock-board-ui/src/components/EndpointDrawer.tsx` — `prevBranchIndexRef` so studio tab resets only on real branch switches

## Deviations

- Create-mode delay smoke uses an explicit **120s** `testTimeout` because Ant Design timer handles keep the Vitest worker alive ~50s after sync asserts; default 30s falsely timed out despite green assertions
- Smoke path is fireEvent-only (no `userEvent.setup`) — unused/partial user-event left hanging handles or hung clicks under create-mode 故障

## Verification

- `npx vitest run --maxWorkers=1 --pool=threads -t "renders delay field with label" src/components/EndpointDrawer.test.tsx` → EXIT 0
- `npx vitest run --maxWorkers=1 --pool=threads src/components/EndpointDrawer.test.tsx src/components/MatchingRuleFields.test.tsx src/components/TryMatchPanel.test.tsx` → **67 passed**, EXIT 0
- `npx tsc -p tsconfig.app.json --noEmit` → EXIT 0

## Self-Check: PASSED

- [x] `openStudioTab` present; create-mode delay label/presets/clear coverage kept
- [x] Named delay smoke exits 0 under raised timeout
- [x] MatchingRuleFields.tsx git diff empty
- [x] Gate 67/67 + tsc clean
- [x] No Phase 18 try-match API / no new npm deps

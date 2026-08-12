---
phase: 25-call-log-near-miss
plan: 01
subsystem: ui
tags: [NearMissSection, TryMatchPanel, Vitest, LOGN-01, near-miss]

requires:
  - phase: 21-panel-near-miss
    provides: NearMissCandidate DTO + try-match-near-misses presentation contract
  - phase: 24-matching-studio-try-match-multipart
    provides: TryMatchPanel with inline NearMissSection (extract deferred here)
provides:
  - Shared NearMissSection + failedBodyLine module
  - Optional data-testid defaulting to try-match-near-misses
  - Isomorphic NearMissSection Vitest (title / branch / hide distance / empty omit)
  - TryMatchPanel import of shared section (Phase 21 smoke green)
affects:
  - 25-04 CallLogs expand diagnose + honesty Alert (imports shared section)
  - 25-02/03 backend diagnose-from-log (unchanged by this plan)

tech-stack:
  added: []
  patterns:
    - Presentation-only NearMissSection bound to NearMissCandidate[]; hide distance; empty → null
    - data-testid prop for dual-surface mount (try-match vs log-near-misses)

key-files:
  created:
    - mock-board-ui/src/components/NearMissSection.tsx
    - mock-board-ui/src/components/NearMissSection.test.tsx
  modified:
    - mock-board-ui/src/components/TryMatchPanel.tsx
    - mock-board-ui/src/components/TryMatchPanel.test.tsx

key-decisions:
  - "Shared module at components/NearMissSection.tsx (UI-SPEC path)"
  - "data-testid optional prop defaults to try-match-near-misses (D-02 Phase 21 lock)"
  - "Isomorphic List cases moved to NearMissSection.test; TryMatchPanel keeps evaluate→section smoke"
  - "Did not mark LOGN-01 complete in REQUIREMENTS — CallLogs wiring is plan 04"

patterns-established:
  - "TryMatchPanel and (later) CallLogsPage import the same NearMissSection — no duplicated List markup (Pitfall 7)"
  - "Server failedQuery/Header/Body summaries only; never render distance"

requirements-completed: [LOGN-01]

duration: 25min
completed: 2026-08-12
---

# Phase 25 Plan 01: Extract NearMissSection + TryMatch import Summary

**Shared `NearMissSection` extracted from TryMatchPanel with isomorphic Vitest; try-match contract stays green under `try-match-near-misses`**

## Performance

- **Duration:** ~25 min
- **Started:** 2026-08-12T00:02:00Z
- **Completed:** 2026-08-12T00:14:35Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments

- Extracted `failedBodyLine` + `NearMissSection` into `components/NearMissSection.tsx` with optional `data-testid` (default `try-match-near-misses`)
- Shared Vitest covers title「接近命中的分支」, branch label, hide distance/距离/得分, empty omit, custom testid for CallLogs
- TryMatchPanel imports shared module; private duplicate removed; evaluate→section smoke retained
- CallLogsPage / Java / package.json untouched (plans 02–04)

## Task Commits

1. **Task 1: Extract NearMissSection module + shared Vitest** - `3d529a5` (feat)
2. **Task 2: TryMatchPanel import shared section; keep smoke** - `80c6dde` (refactor)

**Plan metadata:** (this commit)

## Files Created/Modified

- `mock-board-ui/src/components/NearMissSection.tsx` — shared near-miss List chrome
- `mock-board-ui/src/components/NearMissSection.test.tsx` — isomorphic Vitest
- `mock-board-ui/src/components/TryMatchPanel.tsx` — import shared; delete private section
- `mock-board-ui/src/components/TryMatchPanel.test.tsx` — slim isomorphic cases; keep smoke; rewrite Phase 24 “no extract” assert

## Decisions Made

- Followed plan/UI-SPEC path and default testid contract exactly
- Left REQUIREMENTS.md LOGN-01 unchecked until CallLogs expand wires the shared section (plan 04)

## Deviations from Plan

None - plan executed exactly as written

## Issues Encountered

None

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Shared UI ready for CallLogs import in plan 04
- Plans 02/03 (SnapshotBodyReconstructor + diagnose-from-log API) can proceed independently of this extract
- Wave 3 (25-04) blocked on 25-01 ✓ + 25-03

---
*Phase: 25-call-log-near-miss*
*Completed: 2026-08-12*

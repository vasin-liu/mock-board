---
phase: 25-call-log-near-miss
plan: 04
subsystem: ui
tags: [CallLogsPage, getLogNearMiss, honesty-Alert, NearMissSection, Vitest, LOGN-01, LOGN-02, LOGN-03]

requires:
  - phase: 25-call-log-near-miss
    provides: Shared NearMissSection (plan 01) + GET /api/logs/{id}/near-miss (plan 03)
provides:
  - getLogNearMiss client + LogNearMissResponse types
  - CallLogs expand lazy diagnose + honesty Alert + config-drift note
  - NearMissSection under data-testid=log-near-misses
  - Vitest matrix: always-fetch, section, honesty triad, empty rules, hide distance
affects:
  - Phase 25 verify / UAT (CallLogs expand UX)

tech-stack:
  added: []
  patterns:
    - Expand always fetches getLogNearMiss (independent of snapshotPresent); cancel on unmount/id
    - Server warnings[] → Alert; empty nearMisses omit List; never client-rank
    - Shared NearMissSection import only (Pitfall 7)

key-files:
  created: []
  modified:
    - mock-board-ui/src/api/logs.ts
    - mock-board-ui/src/components/CallLogsPage.tsx
    - mock-board-ui/src/components/CallLogsPage.test.tsx

key-decisions:
  - "Refetch diagnose every expand mount — no MVP cache (D-04 / UI-SPEC)"
  - "Config-drift secondary always shown when diagnose OK (even empty+no warnings)"
  - "Honesty Alert title locked 接近命中诊断不完整; body = warnings.join(\\n)"

patterns-established:
  - "CallLogs expand: Alert → config-drift → NearMissSection(log-near-misses)"
  - "getLogNearMiss parallel to getLog; snapshot path unchanged"

requirements-completed: [LOGN-01, LOGN-02, LOGN-03]

duration: 45min
completed: 2026-08-12
---

# Phase 25 Plan 04: CallLogs expand diagnose + honesty Alert Summary

**Call Logs expand lazy-fetches `getLogNearMiss`, shows Chinese honesty Alert + shared `NearMissSection` under `log-near-misses` — isomorphic with try-match, no client ranking**

## Performance

- **Duration:** ~45 min
- **Started:** 2026-08-12T00:54:00Z
- **Completed:** 2026-08-12T01:31:00Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments

- Added `LogNearMissResponse` + `getLogNearMiss` → `GET /api/logs/{id}/near-miss` (reuses `NearMissCandidate`)
- `LogExpandPanel` always fetches diagnose on expand; honesty Alert + config-drift + shared NearMissSection
- Vitest matrix: always-fetch (even snapshot absent), section mount, honesty triad, empty+Alert, empty silent, hide distance
- Zero new npm deps; package.json untouched; no duplicated List markup

## Task Commits

1. **Task 1: getLogNearMiss client + CallLogs expand wire** - `25fdbae` (feat)
2. **Task 2: CallLogsPage Vitest — expand section + honesty matrix** - `b6a9fbd` (test)

**Plan metadata:** (this commit)

## Files Created/Modified

- `mock-board-ui/src/api/logs.ts` — `LogNearMissResponse` + `getLogNearMiss`
- `mock-board-ui/src/components/CallLogsPage.tsx` — expand diagnose + Alert + NearMissSection
- `mock-board-ui/src/components/CallLogsPage.test.tsx` — Phase 25 expand honesty matrix

## Decisions Made

- Followed UI-SPEC copy locks exactly (loading / error / Alert title / config-drift)
- Config-drift note always when diagnose succeeds; Alert/section follow empty rules
- Did not touch plan 05 backend regression files

## Deviations from Plan

None - plan executed exactly as written

## Issues Encountered

None

## Verification Results

| Check | Result |
|-------|--------|
| `npm test -- CallLogsPage NearMissSection TryMatchPanel` | GREEN (55 passed) |
| Expand always calls getLogNearMiss | covered |
| Honesty triad → `log-near-miss-honesty` | covered |
| Empty + warnings → Alert alone | covered |
| Empty + no warnings → no Alert/section | covered |
| Distance hidden | covered |
| package.json | untouched |
| NearMissSection import only (no List fork) | verified |

## Next Phase Readiness

- LOGN-01/02/03 UI complete; phase 25 plans 01–05 all have SUMMARYs on disk
- Ready for phase verify / milestone closeout

## Self-Check: PASSED

- `logs.ts` exports `getLogNearMiss` fetching `/near-miss`
- `CallLogsPage` imports `NearMissSection` from `./NearMissSection`
- Expand always calls `getLogNearMiss` (not gated on snapshotPresent)
- Honesty Alert + `log-near-misses` testids match UI-SPEC
- Vitest green for CallLogsPage + NearMissSection + TryMatchPanel
- No duplicated NearMiss List in CallLogsPage

---
*Phase: 25-call-log-near-miss*
*Completed: 2026-08-12*

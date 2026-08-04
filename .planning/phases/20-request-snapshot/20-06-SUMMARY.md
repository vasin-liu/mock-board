---
phase: 20-request-snapshot
plan: 06
subsystem: ui
tags: [request-snapshot, CallLogsPage, expand, truncation-tag, getLog, SNAP-01, D-07, D-15]

requires:
  - phase: 20-request-snapshot
    provides: getLog(id) + list snapshot flags (20-05 / 20-04)
provides:
  - CallLogsPage expand 请求快照 section (log-request-snapshot)
  - Tag 已截断 (log-snapshot-truncated-tag) distinct from 请求体超限
  - Green Vitest expand/getLog/absent/error coverage
affects:
  - Phase 20 verifier (plans 00-06 complete)

tech-stack:
  added: []
  patterns:
    - "Expand fetch getLog only when requestSnapshotPresent (D-15)"
    - "Match-buffer 请求体超限 vs snapshot 已截断 never share one Tag (D-07)"
    - "Omit entire 请求快照 section when present=false"

key-files:
  created: []
  modified:
    - mock-board-ui/src/components/CallLogsPage.tsx
    - mock-board-ui/src/components/CallLogsPage.test.tsx

key-decisions:
  - "No module-level detail cache — refetch on expand mount avoids Vitest cross-case pollution"
  - "Tag warning color for 已截断; no secondary 用此日志填充试匹配 CTA"
  - "No Settings/snapshot enable toggle (D-03 / T-20-19)"

patterns-established:
  - "Section order: 请求信息 → 请求快照 (conditional) → 响应信息 with marginTop 24"
  - "Detail error copy: 快照详情加载失败，请收起后重试"

requirements-completed: [SNAP-01, SNAP-03]

coverage:
  - id: D1
    description: Expand with requestSnapshotPresent fetches getLog and shows 请求快照 + 已截断 Tag
    requirement: SNAP-01
    verification:
      - kind: unit
        ref: CallLogsPage.test.tsx#expand with requestSnapshotPresent fetches getLog and shows 已截断 Tag
        status: pass
    human_judgment: false
  - id: D2
    description: Absent snapshot omits 请求快照 section and false 已截断 Tag; 请求体超限 remains
    requirement: SNAP-01
    verification:
      - kind: unit
        ref: CallLogsPage.test.tsx#absent snapshot omits 请求快照 section on expand
        status: pass
    human_judgment: false
  - id: D3
    description: Detail load error shows retry message without snapshot body
    requirement: SNAP-01
    verification:
      - kind: unit
        ref: CallLogsPage.test.tsx#detail load error shows retry message without false truncation Tag
        status: pass
    human_judgment: false

duration: 18min
completed: 2026-08-04
status: complete
---

# Phase 20 Plan 06: CallLogsPage 请求快照 expand + truncation Tag Summary

**Call Logs expand now fetches getLog when a snapshot is present, shows 请求快照 with 「已截断」 Tag separately from match-buffer 「请求体超限」, and omits the section when absent (SNAP-01 / D-07 / D-15).**

## Performance

- **Duration:** 18 min
- **Started:** 2026-08-04T15:01:48Z
- **Completed:** 2026-08-04T15:20:00Z
- **Tasks:** 2/2
- **Files modified:** 2

## Accomplishments

- Un-skipped Wave 0 Vitest; mock `getLog`; assert present/truncated/absent/error paths
- Inserted 请求快照 between 请求信息 and 响应信息 with Spin loading + error copy
- Tag `已截断` (`log-snapshot-truncated-tag`, warning) only under snapshot section; 请求体超限 unchanged
- No secondary seed CTA; no Settings toggle
- Vitest 15/15 green (`--maxWorkers=1 --pool=threads`)

## Task Commits

| Task | Commit | Message |
|------|--------|---------|
| 1 RED | `7459a23` | test(20-06): add failing CallLogsPage snapshot expand Vitest |
| 2 GREEN | `9b6ed21` | feat(20-06): show 请求快照 on Call Logs expand |

## Decisions Made

- Skip optional module detail cache so expand remount always hits mocked `getLog` cleanly in tests
- Truncation Tag uses AntD `warning` color (UI-SPEC gold/warning — not accent flood)
- SNAP-01 closed via expand truncation visibility; SNAP-03 already closed in 20-05 (re-confirmed)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] RTL `getByText('[REDACTED]')` failed on nested JSON text**
- **Found during:** Task 2 GREEN verify
- **Issue:** Stored redacted header lives inside monospace JSON `pre`; exact text node match missed
- **Fix:** Assert via `log-request-snapshot` `toHaveTextContent('[REDACTED]')`
- **Files modified:** `CallLogsPage.test.tsx`
- **Commit:** `9b6ed21`

## TDD Gate Compliance

- RED commit `7459a23` then GREEN `9b6ed21` — gate sequence satisfied

## Threat Flags

None — consumes existing GET `/api/logs/{id}` only when `requestSnapshotPresent` (T-20-17); Tag honesty D-07 (T-20-18); no Settings toggle (T-20-19).

## Known Stubs

None.

## Self-Check: PASSED

- FOUND: `mock-board-ui/src/components/CallLogsPage.tsx` (`log-request-snapshot`)
- FOUND: `mock-board-ui/src/components/CallLogsPage.test.tsx` (`log-snapshot-truncated-tag`)
- FOUND: commits `7459a23`, `9b6ed21`

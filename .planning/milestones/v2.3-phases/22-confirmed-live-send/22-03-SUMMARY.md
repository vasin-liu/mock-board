---
phase: 22-confirmed-live-send
plan: 03
subsystem: ui
tags: [live-send, TryMatchPanel, Modal, postTryMatchLive, antd, vitest, D-11, D-12, LIVE-01, LIVE-02]

requires:
  - phase: 22-confirmed-live-send
    provides: POST /api/endpoints/try-match/live server + confirm/draft gates (22-02)
provides:
  - postTryMatchLive admin-relative client (no mock.port fetch)
  - Secondary danger CTA 真发到 Mock 面 + confirm Modal with three side-effect bullets
  - formDirty prop gate + in-flight double-submit guard
  - Enabled Vitest Phase 22 live send matrix (24/24 green)
affects: [22-04]

tech-stack:
  added: []
  patterns:
    - "postTryMatchLive mirrors postTryMatch; network fallback 真发失败，请稍后重试"
    - "Controlled AntD Modal; onOk returns Promise; okButtonProps.danger + loading"
    - "liveInFlightRef + liveLoading prevent double live POST (Pitfall 7)"
    - "formDirty?: boolean prop tested here; EndpointDrawer wiring deferred 22-04"

key-files:
  created: []
  modified:
    - mock-board-ui/src/api/tryMatch.ts
    - mock-board-ui/src/components/TryMatchPanel.tsx
    - mock-board-ui/src/components/TryMatchPanel.test.tsx

key-decisions:
  - "Modal body hosts try-match-live-modal testid; confirm/cancel use ok/cancelButtonProps testids for RTL stability"
  - "onOk returns handleLiveConfirm() Promise so AntD keeps Modal open while in-flight"
  - "LIVE-02 dirty/create disable via formDirty prop + missing endpointId; drawer wire remains 22-04"

patterns-established:
  - "Evaluate primary CTA unchanged; live is secondary danger Button in same Space gap=8"
  - "Client never browser-fetches mock.port — admin /api/endpoints/try-match/live only"

requirements-completed: [LIVE-01, LIVE-02]

duration: 25min
completed: 2026-08-05
status: complete
---

# Phase 22 Plan 03: postTryMatchLive + TryMatchPanel Modal/CTA Summary

**Admin-plane `postTryMatchLive` plus secondary danger CTA and side-effect confirm Modal, with evaluate chrome locked and Vitest live matrix green.**

## Performance

- **Duration:** 25 min
- **Started:** 2026-08-05T12:35:47Z
- **Completed:** 2026-08-05T13:00:32Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments

- `postTryMatchLive` POSTs `/api/endpoints/try-match/live` with `{ confirm, sample, timeoutMs? }`; reuses `TryMatchApiError`; never fetches mock.port from the browser
- `TryMatchPanel` adds secondary **真发到 Mock 面**, controlled Modal with three locked side-effect bullets, target line, and saved-scope note
- Live CTA disabled when `formDirty` or missing `endpointId`; in-flight disables CTA + Modal OK loading; evaluate title/CTA unchanged
- Enabled Wave 0 Vitest describe; 24/24 `TryMatchPanel.test.tsx` green

## Task Commits

Each task was committed atomically:

1. **Task 1: Add postTryMatchLive + live response types** - `3cc8f53` (feat)
2. **Task 2: TryMatchPanel secondary CTA + confirm Modal** - `eecd08a` (test RED) → `e9a0dc5` (feat/fix Modal) → `1487e83` (feat polish: Promise onOk, Tooltip span, in-flight ref)

**Plan metadata:** docs(22-03) close-out commit (SUMMARY + STATE + ROADMAP)

## Files Created/Modified

- `mock-board-ui/src/api/tryMatch.ts` — `TryMatchLiveRequestBody` / `TryMatchLiveResponse` + `postTryMatchLive`
- `mock-board-ui/src/components/TryMatchPanel.tsx` — `formDirty` prop, live CTA, Modal, live result placeholder, error Alert
- `mock-board-ui/src/components/TryMatchPanel.test.tsx` — enabled Phase 22 live send cases (Modal/dirty/in-flight)

## Decisions Made

- Put `data-testid="try-match-live-modal"` on Modal body wrapper (not `modalRender`) so dialog a11y + footer buttons stay discoverable; confirm/cancel also get button testids via `okButtonProps` / `cancelButtonProps`
- Return the live Promise from Modal `onOk` so Ant Design keeps the dialog open and shows OK loading during flight
- `liveInFlightRef` guards double-submit before React re-renders `liveLoading`
- EndpointDrawer `formDirty` wiring deferred to 22-04; panel accepts prop for Vitest now

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 2 - Missing Critical] Modal onOk must return the live Promise**
- **Found during:** Task 2 (in-flight / Cancel Vitest)
- **Issue:** `onOk={() => void handleLiveConfirm()}` discarded the Promise; AntD closed Modal immediately, breaking Cancel/in-flight button queries
- **Fix:** `onOk={() => handleLiveConfirm()}` + body testid + confirm/cancel button testids; `liveInFlightRef` for sync double-submit guard
- **Files modified:** `TryMatchPanel.tsx`, `TryMatchPanel.test.tsx`
- **Verification:** Vitest Phase 22 live send 6/6 green; full file 24/24
- **Committed in:** `e9a0dc5`, `1487e83`

---

**Total deviations:** 1 auto-fixed (1 missing critical)
**Impact on plan:** Required for D-12 Modal lifecycle / Pitfall 7; no scope creep.

## Issues Encountered

None beyond the onOk Promise fix above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Ready for 22-04 (EndpointDrawer `formDirty` wire + live result polish / LIVE-02 full UI slice)
- Evaluate near-miss / BranchSelector untouched; zero new npm deps
- Soft「打开调用日志」deep-link remains P2

## Self-Check: PASSED

- [x] `postTryMatchLive` targets `/api/endpoints/try-match/live`; no absolute http(s)/loopback fetch in `tryMatch.ts`
- [x] Primary CTA remains 运行试匹配; title 试匹配（不发真实请求）
- [x] Modal lists three side-effect bullets before live API; Cancel → zero live fetch
- [x] `formDirty` / missing `endpointId` disables `try-match-live`
- [x] In-flight prevents double live POST
- [x] `npx vitest run src/components/TryMatchPanel.test.tsx --maxWorkers=1 --pool=threads` → 24 passed
- [x] `git log --grep=22-03` returns task commits

---
*Phase: 22-confirmed-live-send*
*Completed: 2026-08-05*

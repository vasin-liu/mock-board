---
phase: 18-try-match-dry-run
plan: 04
subsystem: ui
tags: [TryMatchPanel, tryMatch, vitest, TRY-01, TRY-02, TRY-03, D-04, D-05, D-06, D-07, D-10, D-11]

requires:
  - phase: 18-try-match-dry-run
    plan: 03
    provides: POST /api/endpoints/try-match + TryMatchResponse contract
provides:
  - Thin api/tryMatch.ts postTryMatch client (D-11)
  - TryMatchPanel paste editors + 运行试匹配 + attribution result (TRY-01..03, D-10)
  - Vitest paste/run/source-Tag/attribution coverage (D-12)
affects: [18-try-match-dry-run wave 5 log-seed + EndpointDrawer wiring]

tech-stack:
  added: []
  patterns:
    - "postTryMatch → POST /api/endpoints/try-match; TryMatchApiError from ProblemDetail"
    - "Draft-first scope via getDraftConfig; endpoint scope when no mappable draft (D-04/D-05)"
    - "Result displays AttributionPayload fields only — 计分说明 / 命中规则 / 兜底说明 (D-06)"

key-files:
  created:
    - mock-board-ui/src/api/tryMatch.ts
  modified:
    - mock-board-ui/src/components/TryMatchPanel.tsx
    - mock-board-ui/src/components/TryMatchPanel.test.tsx

key-decisions:
  - "Local Form + onValuesChange for run enablement (jsdom/useWatch unreliable with fireEvent)"
  - "Log-seed deferred to plan 05; EndpointDrawer still mounts bare TryMatchPanel"
  - "fireEvent over userEvent in Vitest to avoid AntD open-handle hangs"

patterns-established:
  - "Pattern: vi.hoisted postTryMatch mock + ConfigProvider motion/wave disabled"
  - "Pattern: try-match-run / try-match-result testids; source Tags 未保存草稿 / 已保存"

requirements-completed: [TRY-01, TRY-02, TRY-03]

coverage:
  - id: D1
    description: Locked title + try-match-panel; idle 尚未运行试匹配; no 即将提供
    requirement: TRY-01
    verification:
      - kind: unit
        ref: mock-board-ui/src/components/TryMatchPanel.test.tsx
        status: pass
    human_judgment: false
  - id: D2
    description: Run disabled without method/path; enabled when both filled
    requirement: TRY-01
    verification:
      - kind: unit
        ref: mock-board-ui/src/components/TryMatchPanel.test.tsx
        status: pass
    human_judgment: false
  - id: D3
    description: Paste → run mocked postTryMatch → attribution + 配置状态码
    requirement: TRY-03
    verification:
      - kind: unit
        ref: mock-board-ui/src/components/TryMatchPanel.test.tsx
        status: pass
    human_judgment: false
  - id: D4
    description: scopeUsed draft → 未保存草稿; endpoint → 已保存 + 无接口匹配/兜底说明
    requirement: TRY-02
    verification:
      - kind: unit
        ref: mock-board-ui/src/components/TryMatchPanel.test.tsx
        status: pass
    human_judgment: false

duration: 25min
completed: 2026-08-01
status: complete
---

# Phase 18 Plan 04: TryMatchPanel paste/run/result Summary

**Wired evaluate-only try-match UI: sample paste editors, draft-first `postTryMatch`, and call-log attribution vocabulary without mock-plane traffic**

## Performance

- **Duration:** ~25 min
- **Started:** 2026-08-01T00:43:00Z
- **Completed:** 2026-08-01T01:08:00Z
- **Tasks:** 2 (RED then GREEN)
- **Files modified:** 3 (+ SUMMARY)

## Accomplishments

- Added `api/tryMatch.ts` — types + `postTryMatch` to `/api/endpoints/try-match` with ProblemDetail-aware `TryMatchApiError`
- Replaced Empty shell in `TryMatchPanel` with 样本请求 editors, primary CTA **运行试匹配**, and result region (source Tags, outcome, optional 配置状态码, AttributionPayload labels)
- Expanded Vitest (6) covering enablement, draft/endpoint scopes, attribution, default-branch Tag
- Zero new npm deps; package.json untouched; no log-seed / EndpointDrawer wiring (plan 05)

## Task Commits

Single atomic commit for this plan (per executor instructions):

1. **Task 1+2: RED/GREEN tryMatch client + TryMatchPanel** - `feat(18-04): wire TryMatchPanel paste/run/result via tryMatch client`

**Plan metadata:** included in same commit as SUMMARY

## Files Created/Modified

- `mock-board-ui/src/api/tryMatch.ts` - Thin POST client + types (D-11)
- `mock-board-ui/src/components/TryMatchPanel.tsx` - Paste / run / result UI (D-04..D-07, D-10)
- `mock-board-ui/src/components/TryMatchPanel.test.tsx` - Vitest paste/run/attribution (D-12)
- `.planning/phases/18-try-match-dry-run/18-04-SUMMARY.md` - This summary

## Decisions Made

- Prefer `onValuesChange` + local `sampleReady` over `Form.useWatch` so fireEvent-driven Vitest enablement stays reliable under AntD 6 / jsdom
- Prefer `fireEvent` over `userEvent` (repo pattern) to avoid Vitest hangs with Ant Design
- Keep sample form local (not nested into EndpointDrawer `responses` paths)

## Deviations from Plan

- Vitest uses `fireEvent` instead of `userEvent` for fill/click — required to avoid hangs seen with `userEvent.type` on this host (same class of issue as EndpointDrawer D-10 notes).

**Total deviations:** 1
**Impact on plan:** Positive — same assertions; stable GREEN

## Issues Encountered

- First vitest run hung on `userEvent`; switched to fireEvent + hoisted mock.
- `Form.useWatch` did not flip run enablement after `fireEvent.change`; fixed via `onValuesChange`.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

Ready for plan 05: log-seed control + EndpointDrawer `getDraftConfig` / `endpointId` props; STUDIO tab gates remain on locked title + try-match-panel.

## Verification

```text
.\node_modules\.bin\vitest.cmd run --maxWorkers=1 --pool=threads src/components/TryMatchPanel.test.tsx
Test Files  1 passed (1)
     Tests  6 passed (6)
```

## Self-Check: PASSED

- [x] tryMatch.ts posts to `/api/endpoints/try-match`
- [x] Locked title + `data-testid="try-match-panel"` preserved
- [x] Result shows server AttributionPayload only (no client 原因 builder)
- [x] No mock-plane fetch; no log-seed; package.json untouched
- [x] TryMatchPanel.test.tsx GREEN (6)

---
*Phase: 18-try-match-dry-run*
*Completed: 2026-08-01*

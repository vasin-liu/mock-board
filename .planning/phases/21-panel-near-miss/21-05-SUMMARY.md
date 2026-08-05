---
phase: 21-panel-near-miss
plan: 05
subsystem: ui
tags: [react, antd, try-match, near-miss, vitest]

requires:
  - phase: 21-04
    provides: TryMatchResponse.nearMisses from TryMatchService.evaluate
provides:
  - NearMissCandidate / FailedAssertDetail client types on tryMatch.ts
  - TryMatchPanel tertiary List 「接近命中的分支」 under try-match-near-misses
  - Enabled Vitest matrix (title / OR copy / omit / hide distance)
affects: [phase-22-live-send, verify-phase-21]

tech-stack:
  added: []
  patterns:
    - "Render-only near-miss: server failedQuery/failedHeader/failedBody summaries; no client assert builder (D-07)"
    - "Omit near-miss section when nearMisses empty/absent; hide diagnostic distance in UI (D-09)"

key-files:
  created: []
  modified:
    - mock-board-ui/src/api/tryMatch.ts
    - mock-board-ui/src/components/TryMatchPanel.tsx
    - mock-board-ui/src/components/TryMatchPanel.test.tsx

key-decisions:
  - "Section title 接近命中的分支 via Typography.Text strong; AntD List size=small after Attribution Descriptions"
  - "failedBody renders server summary as-is (fallback path/op/expected/actual join only when summary absent)"
  - "CallLogsPage untouched; no primary Button in near-miss block (NEAR-03, D-09)"
  - "Zero new npm deps (D-10)"

patterns-established:
  - "Near-miss is tertiary inside try-match-result; primary CTA remains 运行试匹配"
  - "Wave 0 describe.skip enabled in 21-05 with real evaluate fixtures"

requirements-completed: [NEAR-01, NEAR-02, NEAR-03]

coverage:
  - id: D1
    description: "tryMatch.ts NearMissCandidate + TryMatchResponse.nearMisses mirror D-08"
    requirement: NEAR-01
    verification:
      - kind: other
        ref: "npx tsc --noEmit -p tsconfig.json (mock-board-ui)"
        status: pass
    human_judgment: false
  - id: D2
    description: "TryMatchPanel shows 接近命中的分支 List with server OR summaries; omits when empty; hides distance"
    requirement: NEAR-02
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/TryMatchPanel.test.tsx#Phase 21 near-miss"
        status: pass
    human_judgment: false
  - id: D3
    description: "Call Logs / live-send chrome untouched — panel-only near-miss"
    requirement: NEAR-03
    verification:
      - kind: unit
        ref: "TryMatchPanel.test.tsx — no send/recommend button under try-match-near-misses; CallLogsPage not modified"
        status: pass
    human_judgment: false

duration: 20min
completed: 2026-08-05
status: complete
---

# Phase 21 Plan 05: TryMatchPanel Near-Miss List Summary

**Operators see capped runner-up branches under 「接近命中的分支」 after evaluate — server Chinese summaries only, distance hidden, Call Logs clean.**

## Performance

- **Duration:** 20 min
- **Started:** 2026-08-05T08:26:53Z
- **Completed:** 2026-08-05T08:46:00Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments

- Extended `tryMatch.ts` with `NearMissCandidate` / `FailedAssertDetail` and optional `TryMatchResponse.nearMisses`
- Rendered Ant Design `List` (`try-match-near-misses`) after Attribution Descriptions when `nearMisses.length > 0`
- Enabled Wave 0 Vitest suite: title + branch label, 组间或/组内且 as-is, omit when empty, hide numeric distance; Phase 18 CTA/title stay green

## Task Commits

Each task was committed atomically:

1. **Task 1: Extend tryMatch.ts NearMissCandidate types** - `87d5a12` (feat)
2. **Task 2 RED: Vitest near-miss cases** - `956b42d` (test)
3. **Task 2 GREEN: NearMissSection List** - `45132fd` (feat)

**Plan metadata:** `6b72e95` (docs: complete plan)

## Files Created/Modified

- `mock-board-ui/src/api/tryMatch.ts` — D-08 client types + `nearMisses?`
- `mock-board-ui/src/components/TryMatchPanel.tsx` — `NearMissSection` List; Query/Header/Body labels; hide `distance`
- `mock-board-ui/src/components/TryMatchPanel.test.tsx` — enabled Phase 21 describe; real fixtures

## Decisions Made

- Followed UI-SPEC: title 「接近命中的分支」, `marginTop: 16`, secondary `#branchListIndex`, no Card/Collapse/primary Button
- `failedBodyLine` prefers server `summary`; does not rebuild OR Chinese vocabulary in React (D-07)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Distance Vitest fixture branch name contained 「距离」**
- **Found during:** Task 2 GREEN verification
- **Issue:** Assertion `not.toHaveTextContent('距离')` failed because fixture `branchName` was `距离隐藏分支`
- **Fix:** Renamed fixture branch to `诊断排序分支`
- **Files modified:** `TryMatchPanel.test.tsx`
- **Verification:** Vitest 18/18 pass
- **Committed in:** `45132fd`

---

**Total deviations:** 1 auto-fixed (Rule 1)
**Impact on plan:** Test fixture only; no product scope change.

## Issues Encountered

None beyond the fixture naming false positive above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 21 UI surface complete for NEAR-01..03 panel requirements
- Ready for phase verify / Phase 22 live-send (near-miss remains evaluate-result tertiary only)

## Self-Check: PASSED

- FOUND: `mock-board-ui/src/api/tryMatch.ts` (NearMissCandidate / nearMisses)
- FOUND: `mock-board-ui/src/components/TryMatchPanel.tsx` (try-match-near-misses)
- FOUND: commits `87d5a12`, `956b42d`, `45132fd`
- CallLogsPage unmodified; package.json deps unchanged

---
*Phase: 21-panel-near-miss*
*Completed: 2026-08-05*

---
phase: 10-extended-faults
plan: 05
subsystem: ui
tags: [faultMode, EndpointDrawer, antd, vitest, FAULT-08]

requires:
  - phase: 10-extended-faults
    provides: flat faultMode model + BranchConfigValidator (10-01)
provides:
  - FAULT-08 admin UI (fault Select, Alert, Tags, help, payload omit, copy inherit)
  - Vitest/RTL coverage for D-14–D-17, D-19, D-20
affects: [10-06 Playwright extended-fault journey]

tech-stack:
  added: []
  patterns: [flat faultMode form fields, omit-null buildBranchPayload, UI-SPEC verbatim Chinese help]

key-files:
  created: []
  modified:
    - mock-board-ui/src/api/endpoints.ts
    - mock-board-ui/src/components/EndpointDrawer.tsx
    - mock-board-ui/src/components/EndpointDrawer.test.tsx

key-decisions:
  - "Alert uses AntD 6 title prop (message deprecated) with verbatim D-15 copy"
  - "Timeout style uses Radio.Button children for reliable aria-label association"

patterns-established:
  - "faultHelpText(mode, timeoutStyle, malformedPreset) drives always-visible secondary Paragraph under Select"
  - "Sidebar Tag order: status → mode → 默认 → fault (magenta/red/purple) → 延迟"

requirements-completed: [FAULT-08]

duration: 35min
completed: 2026-07-21
---

# Phase 10 Plan 05: EndpointDrawer FAULT-08 UI Summary

**Fault type Select (无/超时/连接重置/畸形) with conditional Radio/Select, Chinese help, warning Alert, sidebar Tags, omit-null payload, and Vitest covering D-14–D-17/D-19/D-20**

## Performance

- **Duration:** 35 min
- **Started:** 2026-07-21T06:55:02Z
- **Completed:** 2026-07-21T07:30:00Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments

- FAULT-08 controls under 响应配置: Select + help + timeout Radio / malformed Select + warning Alert
- `ResponseBranch` / form / `buildBranchPayload` wire `faultMode` / `timeoutStyle` / `malformedPreset` with omit-null semantics (D-02)
- Sidebar fault Tags (magenta/red/purple) alongside orange delay; copy inherits via `structuredClone` (D-16, D-20)
- Timeout requires `delayMs` with verbatim validation; Vitest suite green (37/37)

## Task Commits

1. **Task 1: RED Vitest for fault Select, Alert, Tags, help, payload, copy** - `12e3215` (test)
2. **Task 2: Implement EndpointDrawer fault UI and payload mapping** - `f4f4c49` (feat)

**Plan metadata:** (this commit)

## Files Created/Modified

- `mock-board-ui/src/api/endpoints.ts` — `FaultMode` / `TimeoutStyle` / `MalformedPreset` + fields on `ResponseBranch`
- `mock-board-ui/src/components/EndpointDrawer.tsx` — fault UI, help, Alert, Tags, validators, payload mapping
- `mock-board-ui/src/components/EndpointDrawer.test.tsx` — `faultMode (10-05)` describe block + AntD Select dropdown helpers

## Decisions Made

- Used Ant Design 6 `Alert` `title` (not deprecated `message`) with verbatim UI-SPEC warning copy
- Timeout style rendered as `Radio.Button` children so Form.Item / `aria-label="超时方式"` is queryable in RTL

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] AntD 6 Alert `message` does not render content**
- **Found during:** Task 2 (GREEN)
- **Issue:** Alert warning invisible under Ant Design 6 when using deprecated `message`
- **Fix:** Switch to `title={FAULT_ALERT_MESSAGE}`
- **Files modified:** `EndpointDrawer.tsx`
- **Verification:** Vitest asserts verbatim Alert string
- **Committed in:** `f4f4c49`

**2. [Rule 1 - Bug] Select `role=option` names unreliable; Radio.Group `options` lacked aria name**
- **Found during:** Task 2 (GREEN)
- **Issue:** RTL could not find option/radiogroup accessible names for AntD 6 Select/Radio options API
- **Fix:** Dropdown text click helper; `Radio.Button` children + `aria-label`
- **Files modified:** `EndpointDrawer.tsx`, `EndpointDrawer.test.tsx`
- **Verification:** faultMode Vitest suite green
- **Committed in:** `f4f4c49`

**3. [Rule 2 - Missing Critical] Existing delayMs test regex collided with new help copy**
- **Found during:** Task 2 (GREEN)
- **Issue:** `/延迟.*状态码|状态码.*延迟/` matched「无」help text after FAULT-08 landed
- **Fix:** Narrow negative assertion to conflict-style copy
- **Files modified:** `EndpointDrawer.test.tsx`
- **Verification:** Full EndpointDrawer suite 37/37
- **Committed in:** `f4f4c49`

---

**Total deviations:** 3 auto-fixed (2 bug, 1 missing critical)
**Impact on plan:** Required for AntD 6 + Vitest correctness; no scope creep beyond FAULT-08.

## Issues Encountered

None beyond AntD 6 a11y/API quirks fixed above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Ready for 10-06 Playwright extended-fault journey (depends on 10-03/10-04 dispatch + this UI)
- Backend dispatch plans (10-03/10-04) remain separate

## Self-Check: PASSED

- Key files exist: `EndpointDrawer.tsx`, `endpoints.ts`, `EndpointDrawer.test.tsx`
- Commits: `git log --grep=10-05` → `12e3215`, `f4f4c49`
- Vitest: `npm test -- EndpointDrawer.test.tsx` → 37 passed
- UI-SPEC strings present; `buildBranchPayload` omits fault fields when 无; no status/body disable on fault

---
*Phase: 10-extended-faults*
*Completed: 2026-07-21*

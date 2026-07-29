---
phase: 10-extended-faults
plan: 06
subsystem: testing
tags: [playwright, e2e, gateway-504, FAULT-04, FAULT-08, nyquist, D-19]

requires:
  - phase: 10-03
    provides: ExtendedFaultExecutor + observable FaultDispatch IT (gateway/RST/malformed)
  - phase: 10-04
    provides: LIVE-01 reload + saturation + call-log attribution
  - phase: 10-05
    provides: EndpointDrawer fault Select/Alert/Tags + Vitest
provides:
  - Playwright UI→mock-plane @extended gateway 504 journey (D-19)
  - fillBranchResponse faultMode/timeoutStyle/malformedPreset helpers
  - 10-VALIDATION.md nyquist_compliant + wave_0_complete
affects: [phase-11]

tech-stack:
  added: []
  patterns:
    - "E2E selects AntD Radio.Button via wrapper label (native input hidden)"
    - "getByRole('textbox', { name: '响应体' }) avoids 响应体类型 segmented clash"

key-files:
  created: []
  modified:
    - mock-board-ui/e2e/faults.spec.ts
    - mock-board-ui/e2e/helpers/endpoint.ts
    - .planning/phases/10-extended-faults/10-VALIDATION.md

key-decisions:
  - "Prefer gateway 504 E2E as easiest observable extended fault (D-19)"
  - "Component Select/Alert assertions stay in Vitest 10-05; E2E proves save→LIVE-01→504 only"

patterns-established:
  - "setBranchTimeoutStyle clicks .ant-radio-button-wrapper by Chinese label"
  - "Phase gate: mvn verify + npm test + npm run test:e2e -- faults"

requirements-completed: [FAULT-04, FAULT-08]

duration: 90min
completed: 2026-07-21
---

# Phase 10 Plan 06: Playwright extended-fault journey + gate Summary

**UI→LIVE-01→mock-plane gateway 504 journey green; full Phase 10 automated gate (verify + Vitest + Playwright faults) green; Nyquist validation marked compliant**

## Performance

- **Duration:** ~90 min (includes env recovery: Podman start, npm ci, load-flake retries)
- **Started:** 2026-07-21T09:30:00Z
- **Completed:** 2026-07-21T11:37:00Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments

- `@extended` Playwright journey: faultMode 超时 + 网关 504 + delay → mock plane HTTP 504 body contains `gateway timeout`
- E2E helpers: `setBranchFaultMode` / `setBranchTimeoutStyle` / `setBranchMalformedPreset` + `fillBranchResponse` options
- Phase 6 delay/error/overlay/echo E2E regressions still pass (5/5)
- Full gate: `mvn verify` 235 surefire + 73 failsafe (incl. PG ITs); Vitest 71; Playwright faults 5
- `10-VALIDATION.md`: `nyquist_compliant: true`, `wave_0_complete: true`, per-task rows ✅

## Task Commits

1. **Task 1: Extend E2E helpers and @extended gateway journey** - `2378975` (test)
2. **Task 2: Phase gate + VALIDATION Nyquist** - (this docs commit)

**Plan metadata:** (this commit)

## Files Created/Modified

- `mock-board-ui/e2e/helpers/endpoint.ts` — faultMode helpers; Radio.Button wrapper click; textbox body selector
- `mock-board-ui/e2e/faults.spec.ts` — `@extended` gateway timeout journey
- `.planning/phases/10-extended-faults/10-VALIDATION.md` — Nyquist complete / all task rows green

## Decisions Made

- Kept gateway 504 as the sole required E2E extended journey; malformed optional (backend IT already covers ≥2 modes)
- Did not duplicate EndpointDrawer Vitest assertions in Playwright (D-19 split)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `getByLabel('响应体')` strict-mode clash with 响应体类型**
- **Found during:** Task 1 (RED E2E)
- **Issue:** AntD segmented `aria-label="响应体类型"` matched `getByLabel('响应体')`
- **Fix:** Prefer `getByRole('textbox', { name: '响应体' })`
- **Files modified:** `endpoint.ts`
- **Verification:** Phase 6 delay/error E2E green
- **Committed in:** `2378975`

**2. [Rule 1 - Bug] Hidden Radio input not clickable for 网关 504**
- **Found during:** Task 1 (RED E2E)
- **Issue:** AntD `Radio.Button` native input is `visibility:hidden`; Playwright click timed out
- **Fix:** Click `.ant-radio-button-wrapper` filtered by Chinese label inside radiogroup
- **Files modified:** `endpoint.ts`
- **Verification:** `@extended` E2E green
- **Committed in:** `2378975`

**3. [Rule 3 - Environment] Full `verify` + Vitest in parallel starved workers / flaked script timeout**
- **Found during:** Task 2 gate
- **Issue:** Concurrent Maven verify + Vitest caused fork timeouts; under load `scriptModeRoundTrip` hit 1s GraalJS timeout
- **Fix:** Start Podman machine for PG ITs; run verify and Vitest sequentially; re-run verify alone → BUILD SUCCESS
- **Files modified:** none (environment / process)
- **Verification:** `verify-10-06f.txt` BUILD SUCCESS; `vitest-10-06e.txt` 71 passed; `e2e-10-06-faults3.txt` 5 passed

## Verification

- [x] `mvnw verify` → Tests run: 235 + 73, Failures: 0, BUILD SUCCESS
- [x] `npx vitest run --maxWorkers=1` → 8 files / 71 tests passed
- [x] `npm run test:e2e -- faults` → 5 passed including `@extended`
- [x] `10-VALIDATION.md` nyquist_compliant: true

## Roadmap success criteria (Phase 10)

1–5 covered by plans 10-01…10-05; criterion 6 satisfied by ExtendedFaultDispatchIT (≥2 modes) + Playwright @extended.

## Next

Phase 10 plans complete → `/gsd-verify-work` (human UI-SPEC Tag color sign-off still manual) → Phase 11 配置导入导出.

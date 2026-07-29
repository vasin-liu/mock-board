---
phase: 11-config-import-export
plan: 09
subsystem: testing
tags: [imex, vitest, failsafe, playwright, nyquist, D-09, D-16, D-17, D-18]

requires:
  - phase: 11-config-import-export
    provides: ConfigMigrationPage UX (11-08) + ImportExport API (11-04..11-06) + imex client (11-07)
provides:
  - Green ConfigMigrationPage Vitest suite (7 behaviors, unskipped)
  - ImportExportRoundTripIT failsafe SC-6 LIVE proof
  - Playwright imex.spec export→clear→import→mock-plane journey
  - 11-VALIDATION.md nyquist_compliant
affects: [verify-work, phase-complete]

tech-stack:
  added: []
  patterns:
    - "Phase gate order: Vitest → surefire ApiTest → failsafe *IT → Playwright"
    - "SpaFallbackConfig must list every client route served from Spring static"

key-files:
  created: []
  modified:
    - mock-board-ui/src/components/ConfigMigrationPage.test.tsx
    - mock-board-ui/src/components/ConfigMigrationPage.tsx
    - src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java
    - mock-board-ui/e2e/imex.spec.ts
    - src/main/java/com/mockboard/config/SpaFallbackConfig.java
    - .planning/phases/11-config-import-export/11-VALIDATION.md

key-decisions:
  - "E2E clears via UI REPLACE empty with importSettings unchecked (empty package has no settings)"
  - "SpaFallback /migration forward required for Spring-static SPA deep links (parity with /logs /settings)"
  - "Table rowSelection typed via TableProps to satisfy Ant Design 6 / tsc -b"

patterns-established:
  - "IMEX E2E prefers paste JSON + REPLACE confirm word「替换」; skip backup download in CI"
  - "RoundTrip IT: create → export → REPLACE empty wipe → import package → mockClient GET"

requirements-completed: [IMEX-01, IMEX-02, IMEX-03, IMEX-04, IMEX-05]

coverage:
  - id: D1
    description: ConfigMigrationPage Vitest covers tabs, strategy radios, confirm word, success/error Alerts, export-selected empty guard
    requirement: IMEX-05
    verification:
      - kind: unit
        ref: "mock-board-ui/src/components/ConfigMigrationPage.test.tsx#ConfigMigrationPage"
        status: pass
    human_judgment: false
  - id: D2
    description: ImportExportRoundTripIT proves export → wipe → import → mock-plane LIVE (SC-6 / D-17)
    requirement: IMEX-02
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java#exportWipeImportMockHit"
        status: pass
    human_judgment: false
  - id: D3
    description: Playwright imex.spec export → clear → import → mock-plane call
    requirement: IMEX-01
    verification:
      - kind: e2e
        ref: "mock-board-ui/e2e/imex.spec.ts#export → clear → import → mock-plane call"
        status: pass
    human_judgment: false
  - id: D4
    description: Phase validation marked nyquist_compliant after greens
    verification:
      - kind: other
        ref: ".planning/phases/11-config-import-export/11-VALIDATION.md#nyquist_compliant"
        status: pass
    human_judgment: false

duration: 38min
completed: 2026-07-24
status: complete
---

# Phase 11 Plan 09: Phase gate — Vitest + RoundTrip IT + Playwright LIVE journey Summary

**Unskipped ConfigMigrationPage Vitest (7/7), failsafe ImportExportRoundTripIT (1/1), and Playwright imex LIVE journey (1/1); VALIDATION marked nyquist_compliant**

## Performance

- **Duration:** 38 min
- **Started:** 2026-07-23T16:03:00Z
- **Completed:** 2026-07-23T16:41:00Z
- **Tasks:** 2
- **Files modified:** 6

## Accomplishments

- Full ConfigMigrationPage RTL suite: heading/tabs, strategy radios, conflict default 覆盖, D-09 confirm word, D-16 stay-on-page success Alert, ProblemDetail error Alert, export-selected hidden when empty
- ImportExportRoundTripIT: create → export → REPLACE empty wipe → re-import → mock-plane body match
- Playwright imex.spec: admin export → UI REPLACE clear → UI import paste → `MOCK_PLANE_BASE_URL` 200
- SpaFallback `/migration` forward so Spring-static deep link serves SPA
- `11-VALIDATION.md` Wave 0 complete + `nyquist_compliant: true`

## Task Commits

Each task was committed atomically:

1. **Task 1: ConfigMigrationPage Vitest behavior suite** - `a1b11a3` (test)
2. **Task 2: RoundTrip IT + Playwright imex journey + VALIDATION sign-off** - `4f62e1a` (test)

**Plan metadata:** `de350ba` (docs: complete plan)

## Files Created/Modified

- `mock-board-ui/src/components/ConfigMigrationPage.test.tsx` - Unskipped full IMEX UI behavior suite
- `mock-board-ui/src/components/ConfigMigrationPage.tsx` - TableProps rowSelection typing for tsc -b
- `src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java` - SC-6 round-trip IT
- `mock-board-ui/e2e/imex.spec.ts` - LIVE Playwright journey
- `src/main/java/com/mockboard/config/SpaFallbackConfig.java` - `/migration` SPA forward
- `.planning/phases/11-config-import-export/11-VALIDATION.md` - Nyquist sign-off

## Decisions Made

- E2E unchecks「导入全局设置」when wiping with empty package (validation requires settings when flag true)
- Added SpaFallback `/migration` (was missing vs `/logs`/`/settings`) so deep link works under Spring static
- Ant Design 6: use `TableProps['rowSelection']` instead of removed `TableRowSelection` export

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 2 - Missing Critical] SpaFallback missing `/migration`**
- **Found during:** Task 2 (Playwright imex journey)
- **Issue:** `GET /migration` returned ProblemDetail "No static resource migration" instead of SPA shell
- **Fix:** `registry.addViewController("/migration").setViewName("forward:/index.html")`
- **Files modified:** `src/main/java/com/mockboard/config/SpaFallbackConfig.java`
- **Verification:** Playwright heading「配置迁移」visible; e2e green
- **Committed in:** `4f62e1a` (Task 2)

**2. [Rule 1 - Bug] ConfigMigrationPage tsc -b failures blocked SPA build for E2E**
- **Found during:** Task 2 (`npm run build`)
- **Issue:** `TableRowSelection` not exported from `antd/es/table` under Ant Design 6; test used invalid `PATH` / `title` fields
- **Fix:** `TableProps<Endpoint>['rowSelection']`; conflict type `PATH_METHOD`; drop unknown `title` on ImexApiError
- **Files modified:** `ConfigMigrationPage.tsx`, `ConfigMigrationPage.test.tsx`
- **Verification:** `npm run build` exit 0; Vitest 7/7
- **Committed in:** `4f62e1a` (Task 2)

---

**Total deviations:** 2 auto-fixed (1 missing critical, 1 bug)
**Impact on plan:** Required for Playwright LIVE journey and SPA production build; no scope creep beyond gate.

## Issues Encountered

- Full `mvn verify` with `-DskipTests` also skips failsafe — used `-Dsurefire.skip=true` + failsafe goals for RoundTrip IT
- Empty REPLACE with default `importSettings=true` returns IMEX_VALIDATION — E2E unchecks the box

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 11 plans 01–09 complete; ready for `/gsd-verify-work 11` then milestone/next phase
- Manual UI-SPEC visual sign-off for「配置迁移」layout remains human-only

## Self-Check: PASSED

- [x] key-files exist on disk
- [x] `git log --grep=11-09` has task commits
- [x] Acceptance: Vitest 7/7; RoundTrip IT 1/1; Playwright imex 1/1; `nyquist_compliant: true`
- [x] Verification commands exit 0

---
*Phase: 11-config-import-export*
*Completed: 2026-07-24*

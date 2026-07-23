---
phase: 11-config-import-export
plan: 01
subsystem: testing
tags: [imex, fixtures, nyquist, junit, vitest, playwright, schemaVersion]

requires:
  - phase: 02-end-to-end-skeleton
    provides: MockEndpointApiTest RANDOM_PORT + RestClient pattern; mock.port DynamicPropertySource
  - phase: 10-extended-faults
    provides: GlobalFallbackSettings Vitest wrapper; create-call Playwright MOCK_PLANE_BASE_URL
provides:
  - Golden schemaVersion=1 IMEX classpath fixtures (valid + conflict + unsupported)
  - ImportExportApiTest / ImportExportRoundTripIT Nyquist skeletons
  - ConfigMigrationPage Vitest + e2e/imex.spec.ts skip stubs
affects: [11-02, 11-04, 11-05, 11-06, 11-08, 11-09]

tech-stack:
  added: []
  patterns:
    - "Classpath golden packages under src/test/resources/imex/"
    - "Wave 0 RED ApiTest + Assumptions.abort IT + describe.skip/test.skip UI stubs"

key-files:
  created:
    - src/test/resources/imex/valid-minimal.json
    - src/test/resources/imex/conflict-id.json
    - src/test/resources/imex/conflict-path-method.json
    - src/test/resources/imex/unsupported-schema.json
    - src/test/java/com/mockboard/admin/ImportExportApiTest.java
    - src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java
    - mock-board-ui/src/components/ConfigMigrationPage.test.tsx
    - mock-board-ui/e2e/imex.spec.ts
  modified: []

key-decisions:
  - "Seed UUID 11111111-1111-4111-8111-111111111111 + GET /imex/seed-conflict for D-06 conflict fixtures (ApiTest javadoc)"
  - "RoundTrip IT Assumptions.abort until 11-09; ApiTest stays RED until 11-04+; UI stubs skipped for green Vitest"

patterns-established:
  - "IMEX package shape: schemaVersion + exportedAt + endpoints[] + settings; omit pathType/audit fields"
  - "Nyquist Wave 0: named RED methods + skip stubs before production controller/UI"

requirements-completed: [IMEX-01, IMEX-02, IMEX-03, IMEX-04, IMEX-05]

coverage:
  - id: D1
    description: Four golden IMEX JSON fixtures on classpath (schemaVersion 1 / 99, conflict shapes)
    requirement: IMEX-04
    verification:
      - kind: other
        ref: "Test-Path src/test/resources/imex/*.json + schemaVersion assert"
        status: pass
    human_judgment: false
  - id: D2
    description: ImportExportApiTest skeleton with import-export path and named RED methods
    requirement: IMEX-01
    verification:
      - kind: other
        ref: "./build.ps1 -q -DskipTests test-compile"
        status: pass
    human_judgment: false
  - id: D3
    description: ImportExportRoundTripIT *IT stub for SC-6 journey (aborted until 11-09)
    requirement: IMEX-02
    verification:
      - kind: other
        ref: "src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java exists + compiles"
        status: pass
    human_judgment: false
  - id: D4
    description: ConfigMigrationPage Vitest skip stubs naming D-09 confirm「替换」and 11-09 behaviors
    requirement: IMEX-05
    verification:
      - kind: automated_ui
        ref: "npm test -- ConfigMigrationPage --run (6 skipped)"
        status: pass
    human_judgment: false
  - id: D5
    description: Playwright e2e/imex.spec.ts test.skip journey via /migration + MOCK_PLANE_BASE_URL
    requirement: IMEX-03
    verification:
      - kind: other
        ref: "mock-board-ui/e2e/imex.spec.ts exists; test.skip; no hardcoded 8080"
        status: pass
    human_judgment: false

duration: 9min
completed: 2026-07-23
status: complete
---

# Phase 11 Plan 01: Wave 0 Nyquist stubs + golden IMEX fixtures Summary

**Classpath golden `schemaVersion` packages plus RED/skip Nyquist stubs for admin IMEX API, round-trip IT, Vitest, and Playwright**

## Performance

- **Duration:** 9 min
- **Started:** 2026-07-23T13:30:08Z
- **Completed:** 2026-07-23T13:39:06Z
- **Tasks:** 2
- **Files modified:** 8

## Accomplishments

- Four pretty-printed golden packages under `src/test/resources/imex/` matching RESEARCH package shape (D-04 / A2)
- `ImportExportApiTest` RANDOM_PORT RestClient shell with named RED methods for export/preview/merge/replace/reject
- `ImportExportRoundTripIT` failsafe stub aborted until 11-09; Vitest `describe.skip` + Playwright `test.skip` keep UI mainline green

## Task Commits

Each task was committed atomically:

1. **Task 1: Golden IMEX JSON fixtures** - `b9833b3` (test)
2. **Task 2: RED/stub test files for API, IT, Vitest, Playwright** - `ea5d42d` (test)

**Plan metadata:** (this commit)

## Files Created/Modified

- `src/test/resources/imex/valid-minimal.json` — schemaVersion 1 GET `/imex/demo` + settings
- `src/test/resources/imex/conflict-id.json` — fixed UUID for ID conflict seed
- `src/test/resources/imex/conflict-path-method.json` — different id, `GET /imex/seed-conflict`
- `src/test/resources/imex/unsupported-schema.json` — schemaVersion 99 for IMEX-04 reject
- `src/test/java/com/mockboard/admin/ImportExportApiTest.java` — Nyquist RED API tests
- `src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java` — SC-6 IT stub
- `mock-board-ui/src/components/ConfigMigrationPage.test.tsx` — skipped UI behavior titles
- `mock-board-ui/e2e/imex.spec.ts` — skipped export→import→mock-plane journey

## Decisions Made

- Document seed UUID/path in `ImportExportApiTest` javadoc (JSON comments forbidden)
- Keep ApiTest RED; abort RoundTrip IT; skip UI tests so Wave 0 does not block green Vitest

## Deviations from Plan

None - plan executed exactly as written.

**Note:** `requirements.mark-complete` for IMEX-01..05 was reverted in REQUIREMENTS.md — Wave 0 only scaffolds fixtures/stubs; behaviors land in later plans. SUMMARY still lists plan frontmatter IDs for traceability.

## Issues Encountered

None

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

Ready for **11-02** (IMEX package DTOs and enums). Fixtures and stub method names are the contract for 11-04+.

## Self-Check: PASSED

- All eight key-files.created exist on disk
- `git log --grep=11-01` shows task commits `b9833b3`, `ea5d42d`
- Task 1 acceptance: four fixtures; schemaVersion 1/99; method/path/responses present; no pathType/createdAt
- Task 2 acceptance: four stub files; import-export path present; no ImportExportController; Vitest 6 skipped green; test-compile OK

---
*Phase: 11-config-import-export*
*Completed: 2026-07-23*

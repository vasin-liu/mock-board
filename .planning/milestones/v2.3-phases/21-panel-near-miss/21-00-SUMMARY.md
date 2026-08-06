---
phase: 21-panel-near-miss
plan: 00
subsystem: testing
tags: [near-miss, nyquist, junit, vitest, try-match, wave-0]

requires:
  - phase: 20-request-snapshot
    provides: Evaluate-only TryMatchService + TryMatchPanel result region patterns
provides:
  - NearMissDiagnosticsTest @Disabled scaffold (K-cap, ranking, winner exclusion, live miss empty, boolean-winner golden)
  - Body/Query/Header matcher diagnose/failedRules parity stubs
  - TryMatchServiceTest nearMisses ≤K stubs (no RequestLogWriter)
  - TryMatchPanel describe.skip near-miss UI matrix
affects: [21-01, 21-02, 21-03, 21-04, 21-05]

tech-stack:
  added: []
  patterns:
    - "Wave 0 @Disabled / describe.skip stubs with named cases before production diagnose/ranking"
    - "Compile-safe placeholder asserts documenting D-04/D-05/D-06 contracts"

key-files:
  created:
    - src/test/java/com/mockboard/engine/matching/NearMissDiagnosticsTest.java
  modified:
    - src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java
    - src/test/java/com/mockboard/engine/matching/QueryMatcherTest.java
    - src/test/java/com/mockboard/engine/matching/HeaderMatcherTest.java
    - src/test/java/com/mockboard/admin/TryMatchServiceTest.java
    - mock-board-ui/src/components/TryMatchPanel.test.tsx

key-decisions:
  - "Wave 0 stubs stay @Disabled/describe.skip; no production NearMissDiagnostics or diagnose APIs yet (21-00)"
  - "Compile-safe placeholder asserts (Phase 20 pattern) — no references to missing production symbols"
  - "Vitest skip matrix avoids nearMisses on TryMatchResponse until 21-05 types land"
  - "NEAR-01..04 remain open — stubs only; mark-complete deferred to feature waves"

patterns-established:
  - "Nyquist Wave 0: @Disabled JUnit + describe.skip Vitest naming later verify targets"
  - "BranchSelector.java untouched; BranchSelectorTest remains green"

requirements-completed: []  # Wave 0 scaffolds only; NEAR-* land in 21-01..21-05

coverage:
  - id: D1
    description: NearMissDiagnosticsTest scaffold for K-cap, ranking, winner exclusion, path-miss diagnose, live Stage-1 miss empty, boolean-winner golden
    requirement: NEAR-01
    verification:
      - kind: unit
        ref: mvn -q "-Dtest=NearMissDiagnosticsTest" test (class @Disabled — skipped green)
        status: pass
    human_judgment: false
  - id: D2
    description: Matcher diagnose/failedRules parity stubs (Body flat+OR groups + Chinese 组内且/组间或; Query/Header failedRules)
    requirement: NEAR-02
    verification:
      - kind: unit
        ref: mvn -q "-Dtest=BodyMatcherTest,QueryMatcherTest,HeaderMatcherTest" test (@Disabled methods skipped)
        status: pass
    human_judgment: false
  - id: D3
    description: TryMatchServiceTest nearMisses hit/miss ≤K + no RequestLogWriter contract stubs
    requirement: NEAR-03
    verification:
      - kind: unit
        ref: mvn -q -Dtest=TryMatchServiceTest test (4 @Disabled near-miss methods skipped)
        status: pass
    human_judgment: false
  - id: D4
    description: TryMatchPanel Vitest skip matrix for title 接近命中的分支, OR copy, omit-when-empty, hide distance
    requirement: NEAR-01
    verification:
      - kind: automated_ui
        ref: npx vitest run src/components/TryMatchPanel.test.tsx --maxWorkers=1 --pool=threads (describe.skip Phase 21 near-miss)
        status: pass
    human_judgment: false

duration: 12min
completed: 2026-08-05
status: complete
---

# Phase 21 Plan 00: Wave 0 Near-Miss Test Stubs Summary

**Nyquist Wave 0 scaffolds for panel near-miss diagnose/ranking/service/panel — suites stay green under @Disabled / describe.skip.**

## Performance

- **Duration:** 12 min
- **Started:** 2026-08-05T04:13:45Z
- **Completed:** 2026-08-05T04:25:00Z
- **Tasks:** 2
- **Files modified:** 6

## Accomplishments

- Added `@Disabled` `NearMissDiagnosticsTest` covering K=5 cap, distance−ε ranking, winner exclusion, draft/endpoint path-miss diagnose, live Stage-1 miss empty, and boolean-winner golden (D-04/D-05/D-11)
- Stubbed BodyMatcher `diagnoseJsonAssert` parity (flat + assertGroups) + Chinese OR vocabulary; Query/Header `failedRules` parity (D-06/D-07)
- Stubbed TryMatchServiceTest nearMisses hit/miss ≤5 + empty-candidates + no-log-writer ctor (D-01/D-02/D-03)
- Vitest `describe.skip('Phase 21 near-miss')` for section title / 组间或·组内且 / omit-when-empty / hide distance (D-09/D-10)
- `BranchSelectorTest` green; `BranchSelector.java` untouched

## Task Commits

Each task was committed atomically:

1. **Task 1: Scaffold NearMissDiagnosticsTest + matcher diagnose stubs** - `3b8da4f` (test)
2. **Task 2: Stub TryMatchServiceTest nearMisses + TryMatchPanel Vitest skip matrix** - `e8c2d35` (test)

**Plan metadata:** `cdcb37f` (docs: complete plan)

## Files Created/Modified

- `src/test/java/com/mockboard/engine/matching/NearMissDiagnosticsTest.java` — @Disabled unit scaffold (D-04/D-05/D-11)
- `src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java` — diagnoseJsonAssert + OR vocabulary stubs
- `src/test/java/com/mockboard/engine/matching/QueryMatcherTest.java` — failedRules parity stub
- `src/test/java/com/mockboard/engine/matching/HeaderMatcherTest.java` — failedRules parity stub
- `src/test/java/com/mockboard/admin/TryMatchServiceTest.java` — nearMisses ≤K + no-log-writer stubs
- `mock-board-ui/src/components/TryMatchPanel.test.tsx` — describe.skip Phase 21 near-miss matrix

## Decisions Made

- Keep Wave 0 compile-safe without production `NearMissDiagnostics` / diagnose APIs — placeholder asserts document contracts; later plans remove `@Disabled` / `describe.skip` and wire real calls
- Vitest skip cases avoid typing `nearMisses` on `TryMatchResponse` until 21-05 extends `tryMatch.ts`

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None

## Known Stubs

| Stub | File | Reason |
|------|------|--------|
| `@Disabled` NearMissDiagnosticsTest | NearMissDiagnosticsTest.java | Enable in 21-03 when helper lands |
| `@Disabled` diagnoseJsonAssert methods | BodyMatcherTest.java | Enable in 21-02 |
| `@Disabled` failedRules methods | QueryMatcherTest.java / HeaderMatcherTest.java | Enable in 21-01 |
| `@Disabled` nearMisses methods | TryMatchServiceTest.java | Enable in 21-04 |
| `describe.skip` Phase 21 near-miss | TryMatchPanel.test.tsx | Enable in 21-05 |

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Wave 0 Nyquist stubs ready for Plans 21-01..21-05 to enable + implement
- No blockers; BranchSelector goldens unchanged

## Self-Check: PASSED

- FOUND: NearMissDiagnosticsTest.java, TryMatchPanel.test.tsx, 21-00-SUMMARY.md
- FOUND: commits 3b8da4f, e8c2d35

---
*Phase: 21-panel-near-miss*
*Completed: 2026-08-05*

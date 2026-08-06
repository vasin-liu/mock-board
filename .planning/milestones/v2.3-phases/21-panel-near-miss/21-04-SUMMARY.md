---
phase: 21-panel-near-miss
plan: 04
subsystem: matching
tags: [near-miss, TryMatchService, near-miss-limit, D-01, D-02, D-04, NEAR-03, tdd]

requires:
  - phase: 21-panel-near-miss
    provides: NearMissDiagnostics.analyze + NearMissCandidate (21-03)
provides:
  - TryMatchService.evaluate sole NearMissDiagnostics call site (D-01)
  - mock.try-match.near-miss-limit default 5 (D-04)
  - Hit+miss evaluate always attach capped nearMisses (D-02)
affects: [21-05]

tech-stack:
  added: []
  patterns:
    - "After matchContext: analyze with scoped endpoints; live Stage-1 miss → empty list; live hit → Stage-1 endpoint only"
    - "@Value mock.try-match.near-miss-limit:5; never RequestLogWriter / MockDispatchFilter"

key-files:
  created: []
  modified:
    - src/main/java/com/mockboard/admin/TryMatchService.java
    - src/main/resources/application.yml
    - src/test/java/com/mockboard/admin/TryMatchServiceTest.java
    - src/test/java/com/mockboard/admin/TryMatchApiTest.java

key-decisions:
  - "Sole NearMissDiagnostics call site is TryMatchService.evaluate (D-01)"
  - "Live Stage-1 miss passes empty endpoints; draft/endpoint miss still diagnoses scoped table"
  - "Live hit diagnoses only Stage-1 selected endpoint (RESEARCH Q1)"

patterns-established:
  - "Panel-only near-miss: evaluate response field, never dispatch/logs/404"

requirements-completed: [NEAR-01, NEAR-03, NEAR-04]

coverage:
  - id: D1
    description: evaluate hit+miss attach capped nearMisses from NearMissDiagnostics only
    requirement: NEAR-01
    verification:
      - kind: unit
        ref: mvn -q "-Dtest=TryMatchServiceTest,NearMissDiagnosticsTest,BranchSelectorTest" test
        status: pass
    human_judgment: false
  - id: D2
    description: near-miss-limit defaults to 5; no RequestLogWriter/dispatch coupling
    requirement: NEAR-03
    verification:
      - kind: unit
        ref: TryMatchServiceTest#serviceConstructedWithoutRequestLogWriterDelaySchedulerOrRenderBeans
        status: pass
      - kind: other
        ref: rg NearMiss MockDispatchFilter + CallLogsPage → no matches
        status: pass
    human_judgment: false
  - id: D3
    description: API evaluate response exposes nearMisses array (runner-ups on hit)
    requirement: NEAR-01
    verification:
      - kind: integration
        ref: TryMatchApiTest#draftScope_evaluate_exposesNearMissesArrayWithRunnerUps
        status: pass
    human_judgment: false
  - id: D4
    description: BranchSelector / live winners unchanged (NEAR-04)
    requirement: NEAR-04
    verification:
      - kind: unit
        ref: mvn -q "-Dtest=BranchSelectorTest" test
        status: pass
    human_judgment: false

duration: 52min
completed: 2026-08-05
status: complete
---

# Phase 21 Plan 04: TryMatchService Near-Miss Wire Summary

**TryMatchService.evaluate now always attaches capped `nearMisses` via `NearMissDiagnostics.analyze` (sole call site), with `mock.try-match.near-miss-limit` default 5 — panel-only, never dispatch/logs/404.**

## Performance

- **Duration:** ~52 min
- **Started:** 2026-08-05T07:23:08Z
- **Completed:** 2026-08-05T08:14:54Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments

- Injected `@Value("${mock.try-match.near-miss-limit:5}")` into `TryMatchService`
- After `matchContext` (hit + miss): call `NearMissDiagnostics.analyze` and pass list into `TryMatchResponse`
- Live Stage-1 miss → empty endpoints; live hit → Stage-1 endpoint only; draft/endpoint → scoped table endpoints
- Documented `mock.try-match.near-miss-limit` in `application.yml` (env `MOCK_TRY_MATCH_NEAR_MISS_LIMIT`)
- Enabled Wave 0 nearMisses unit cases; API smoke asserts `nearMisses` array with runner-ups
- Isolation: `MockDispatchFilter` / `CallLogsPage` / `BranchSelector` untouched; no Flyway; zero new deps

## Task Commits

1. **Task 1 RED: failing nearMisses evaluate tests** - `d55a982` (test)
2. **Task 1 GREEN: wire NearMissDiagnostics + yml K** - `f24aadc` (feat)
3. **Task 2: API nearMisses contract smoke** - `b751a51` (test)

## Files Created/Modified

- `TryMatchService.java` — nearMissLimit + diagnoseNearMisses / nearMissEndpoints
- `application.yml` — `mock.try-match.near-miss-limit: 5`
- `TryMatchServiceTest.java` — hit/miss/empty/ctor isolation cases enabled
- `TryMatchApiTest.java` — nearMisses array + runner-up smoke

## Decisions Made

- Live Stage-1 miss emptiness is caller policy (empty list to analyze)
- Live hit scopes diagnose to the Stage-1 `MatchContext.endpoint()` only
- No optional diagnose warnings appended (RESEARCH discretion unused)

## Deviations from Plan

None - plan executed exactly as written.

## Verification Results

- `mvn -q "-Dtest=TryMatchServiceTest,NearMissDiagnosticsTest,BranchSelectorTest" test` — pass
- `mvn -q "-Dtest=TryMatchApiTest,TryMatchServiceTest" test` — pass (MVN_EXIT=0)
- `rg NearMiss|nearMiss|near-miss` on MockDispatchFilter + CallLogsPage — no matches
- Flyway migrations unchanged (V1–V5 only)
- Production `NearMissDiagnostics` references: `TryMatchService.java` only

## Known Stubs

None — evaluate nearMisses fully wired (Wave 0 `@Disabled` stubs removed/enabled).

## TDD Gate Compliance

- RED: `d55a982` test(21-04): add failing nearMisses evaluate tests
- GREEN: `f24aadc` feat(21-04): wire NearMissDiagnostics into evaluate with K limit

## Self-Check: PASSED

- Files: TryMatchService.java, application.yml, TryMatchServiceTest.java, TryMatchApiTest.java, 21-04-SUMMARY.md — FOUND
- Commits: d55a982, f24aadc, b751a51 — FOUND

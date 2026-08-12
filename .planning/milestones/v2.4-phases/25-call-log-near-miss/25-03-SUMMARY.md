---
phase: 25-call-log-near-miss
plan: 03
subsystem: api
tags: [RequestLogNearMissService, NearMissDiagnostics, LogNearMissResponse, LOGN-02, LOGN-03]

requires:
  - phase: 25-call-log-near-miss
    provides: SnapshotBodyReconstructor (plan 02) multipart → BodySnapshot
  - phase: 21-panel-near-miss
    provides: NearMissDiagnostics.analyze + NearMissCandidate DTO + K budget
provides:
  - GET /api/logs/{id}/near-miss diagnose-from-log API
  - LogNearMissResponse nearMisses[] + Chinese warnings[]
  - RequestLogNearMissService reconstruct + analyze (no BranchSelector / no persist)
  - Green RequestLogNearMissServiceTest proofs
affects:
  - 25-04 CallLogs expand getLogNearMiss + honesty Alert
  - TryMatchService javadoc (second admin call site note)

tech-stack:
  added: []
  patterns:
    - Second admin NearMissDiagnostics call site (try-match + log diagnose)
    - Server-owned Chinese warnings[] for absent / truncated / multipart-opaque
    - Historical branchId as winnerBranchId exclusion only

key-files:
  created:
    - src/main/java/com/mockboard/admin/dto/LogNearMissResponse.java
    - src/main/java/com/mockboard/admin/RequestLogNearMissService.java
    - src/test/java/com/mockboard/admin/RequestLogNearMissServiceTest.java
  modified:
    - src/main/java/com/mockboard/admin/RequestLogController.java
    - src/main/java/com/mockboard/admin/TryMatchService.java

key-decisions:
  - "GET /api/logs/{id}/near-miss (read-only recompute)"
  - "warnings[] server Chinese from UI-SPEC fallbacks; null endpointId → empty nearMisses + WARN_ENDPOINT_MISSING"
  - "SnapshotBodyReconstructor constructed in service (not @Component)"
  - "draftConfigForNames=null on analyze — branch names optional for log diagnose"

patterns-established:
  - "Diagnose never BranchSelector.select; never repository.save"
  - "Runner-ups = current RoutingTable for log.endpointId (config-drift documented)"

requirements-completed: [LOGN-02, LOGN-03]

duration: 22min
completed: 2026-08-12
---

# Phase 25 Plan 03: diagnose-from-log API + NearMissDiagnostics recompute Summary

**Admin GET `/api/logs/{id}/near-miss` recomputes nearMisses via SnapshotBodyReconstructor + NearMissDiagnostics.analyze with Chinese honesty warnings — never BranchSelector, never persist**

## Performance

- **Duration:** ~22 min
- **Started:** 2026-08-12T00:24:00Z
- **Completed:** 2026-08-12T00:40:11Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments

- Added `LogNearMissResponse` (`nearMisses` + `warnings`) and thin `RequestLogNearMissService.diagnose`
- Wired `GET /{id}/near-miss` on `RequestLogController`; reconstruct body via plan-02 reconstructor
- Honesty triad: absent / truncated / multipart-opaque (+ null endpointId incomplete)
- Updated TryMatchService javadoc: second admin call site (no longer “sole”)
- Unit proofs: K-cap, no-save, no BranchSelector ctor/field, multipart not string-CONTAINS

## Task Commits

1. **Task 1: LogNearMissResponse + service + GET route** - `a9e5fdd` (feat)
2. **Task 2: Backend proofs** - `b12718c` (test)

**Plan metadata:** (this commit)

## Files Created/Modified

- `LogNearMissResponse.java` — nearMisses + warnings record
- `RequestLogNearMissService.java` — load log → reconstruct → analyze
- `RequestLogController.java` — GET `/{id}/near-miss`
- `TryMatchService.java` — javadoc second call site
- `RequestLogNearMissServiceTest.java` — recompute / honesty / no-persist / no-selector

## Decisions Made

- GET not POST; inject `@Value("${mock.try-match.near-miss-limit:5}")`
- Null `endpointId` short-circuits to empty nearMisses + Chinese incomplete warning (no registry scan)
- Query/headers only when `requestSnapshotPresent`; else empty maps (D-09 / Pattern 2)

## Deviations from Plan

None - plan executed exactly as written

## Issues Encountered

None

## Verification Results

| Check | Result |
|-------|--------|
| `mvn -q "-Dtest=RequestLogNearMissServiceTest,SnapshotBodyReconstructorTest" test` | GREEN |
| GET `/{id}/near-miss` returns LogNearMissResponse | verified |
| No BranchSelector import/ctor/field on service | test `serviceHasNoBranchSelectorDependency` |
| `verify(repository, never()).save` | covered in multiple tests |
| RequestLog / Flyway / MockDispatchFilter / BranchSelector ranking | untouched |
| pom.xml | untouched (zero new Maven deps) |

## Next Phase Readiness

- Plan 04 can call `getLogNearMiss` → render Alert from `warnings[]` + shared NearMissSection
- Try-match evaluate regression left to plan 05

## Self-Check: PASSED

- GET mapping `/{id}/near-miss` returns LogNearMissResponse
- Service uses NearMissDiagnostics.analyze and SnapshotBodyReconstructor
- No BranchSelector import in RequestLogNearMissService
- RequestLog.java / Flyway unchanged
- TryMatchService javadoc no longer claims sole call site
- RequestLogNearMissServiceTest green for K-cap, honesty triad, no-save, multipart not string-CONTAINS

---
*Phase: 25-call-log-near-miss*
*Completed: 2026-08-12*

---
phase: 20-request-snapshot
plan: 04
subsystem: admin-api
tags: [request-snapshot, seedCompleteness, D-11, D-14, list-flags, GET-detail, SNAP-01]

requires:
  - phase: 20-request-snapshot
    provides: RequestLog snapshot columns + SeedCompleteness enum (20-01)
  - phase: 20-request-snapshot
    provides: finalizeLog capture + writer mapping + SnapshotCapture persist ITs (20-03)
provides:
  - RequestLogResponse.fromList / fromDetail with flags + seedCompleteness + warnings
  - GET /api/logs/{id} detail returning redacted snapshot
  - Server-side Pattern 3 completeness derivation (D-11)
  - Green list/detail/404/completeness SnapshotCapture ITs
affects:
  - 20-05 Try Match seed via getLog(id) + Alert matrix
  - 20-06 Call Logs expand fetch detail

tech-stack:
  added: []
  patterns:
    - "fromList omits query/headers/body; fromDetail includes stored redacted snapshot (D-14)"
    - "seedCompleteness + Chinese warnings[] owned server-side (D-11 / UI-SPEC)"
    - "EntityNotFoundException → GlobalExceptionHandler Resource Not Found ProblemDetail"

key-files:
  created: []
  modified:
    - src/main/java/com/mockboard/admin/dto/RequestLogResponse.java
    - src/main/java/com/mockboard/admin/RequestLogService.java
    - src/main/java/com/mockboard/admin/RequestLogController.java
    - src/test/java/com/mockboard/admin/RequestLogIT.java

key-decisions:
  - "Warnings emit UI-SPEC Chinese defaults per completeness level (empty for BODY_FULL)"
  - "Blank/null body with present=true maps QUERY_HEADERS before truncated check"
  - "SNAP-03 UI seed left Pending for 20-05; this plan ships API contract only"

patterns-established:
  - "List metadata flags only — T-20-11 bulk-exfil mitigation proven by IT"
  - "Detail by id only for snapshot payload — T-20-12"

requirements-completed: [SNAP-01]

coverage:
  - id: D1
    description: GET /api/logs list returns snapshot flags + seedCompleteness without query/headers/body text (D-14)
    requirement: SNAP-01
    verification:
      - kind: integration
        ref: RequestLogIT$SnapshotCapture$WhenEnabled#listOmitsBodyFields_detailByIdReturnsSnapshot
        status: pass
    human_judgment: false
  - id: D2
    description: GET /api/logs/{id} returns full redacted snapshot; unknown UUID → 404 Resource Not Found (D-14)
    requirement: SNAP-01
    verification:
      - kind: integration
        ref: RequestLogIT$SnapshotCapture$WhenEnabled#listOmitsBodyFields_detailByIdReturnsSnapshot + detailUnknownId_returns404ProblemDetail
        status: pass
    human_judgment: false
  - id: D3
    description: seedCompleteness Pattern 3 for absent (method_path_only) and truncated (body_partial) (D-11)
    requirement: SNAP-01
    verification:
      - kind: integration
        ref: SnapshotCapture$DefaultOff detail + WhenEnabled#snapshotEnabled_oversizeBody_detailReportsBodyPartial
        status: pass
    human_judgment: false
  - id: D4
    description: SNAP-03 one-click Try Match seed UI deferred to 20-05 (API contract ready)
    requirement: SNAP-03
    verification: []
    human_judgment: true
    rationale: "API list/detail + seedCompleteness shipped here; panel seed Alert wiring is 20-05"

duration: 23min
completed: 2026-08-04
status: complete
---

# Phase 20 Plan 04: Admin list flags + GET detail + seedCompleteness Summary

**List returns snapshot metadata only; GET /api/logs/{id} returns redacted snapshot with server-owned seedCompleteness (D-11/D-14).**

## Performance

- **Duration:** 23 min
- **Started:** 2026-08-04T13:57:21Z
- **Completed:** 2026-08-04T14:20:00Z
- **Tasks:** 2/2
- **Files modified:** 4

## Accomplishments

- Extended `RequestLogResponse` with `fromList` / `fromDetail`, Pattern 3 completeness, and Chinese `warnings[]`
- Added `RequestLogService.get(UUID)` and `GET /api/logs/{id}` on `RequestLogController`
- Enabled Wave 0 stub into live SnapshotCapture ITs (list omission, detail, 404, body_partial / method_path_only)

## Task Commits

1. **Task 1: RequestLogResponse list/detail factories + SeedCompleteness mapping** - `422c9c7` (feat)
2. **Task 2 RED: failing list/detail/404 ITs** - `8e123ca` (test)
3. **Task 2 GREEN: GET /api/logs/{id}** - `78be02a` (feat)

**Plan metadata:** (pending docs commit)

## Files Created/Modified

- `src/main/java/com/mockboard/admin/dto/RequestLogResponse.java` — fromList/fromDetail + deriveCompleteness + warnings
- `src/main/java/com/mockboard/admin/RequestLogService.java` — list→fromList; get(UUID)
- `src/main/java/com/mockboard/admin/RequestLogController.java` — `@GetMapping("/{id}")`
- `src/test/java/com/mockboard/admin/RequestLogIT.java` — SnapshotCapture list/detail/404/completeness ITs

## Decisions Made

- Server emits UI-SPEC Chinese warning strings so Try Match can prefer `warnings[]` without inventing copy
- SNAP-03 requirement checkbox stays open until 20-05 UI seed (API-only slice for this plan)
- Completeness: check body absence before truncated flag (present + empty body → `query_headers`)

## Deviations from Plan

None - plan executed exactly as written.

## TDD Gate Compliance

- Task 2 `tdd="true"`: RED commit `8e123ca` (failing detail/404 before controller) then GREEN `78be02a`.

## Issues Encountered

- PowerShell failsafe nested filter: use `` RequestLogIT`$SnapshotCapture* ``; prefer `test-compile` + failsafe goals with `-Dfrontend.skip=true` (avoid full `verify` npm)

## User Setup Required

None.

## Next Phase Readiness

- Frontend `logs.ts` / TryMatchPanel can call `GET /api/logs/{id}` and branch on `seedCompleteness` (20-05)
- Call Logs expand can fetch detail when `requestSnapshotPresent` (20-06)
- SNAP-03 remains Pending until UI seed lands

## Self-Check: PASSED

- FOUND: `RequestLogResponse.fromList` / `fromDetail` / `seedCompleteness`
- FOUND: `RequestLogController` `@GetMapping("/{id}")`
- FOUND: commits `422c9c7`, `8e123ca`, `78be02a`
- FOUND: SnapshotCapture + full `RequestLogIT` failsafe green

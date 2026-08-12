---
phase: 25-call-log-near-miss
plan: 02
subsystem: api
tags: [SnapshotBodyReconstructor, multipart, BodySnapshot, LOGN-02, D-08]

requires:
  - phase: 23-multipart-engine-model
    provides: RequestSnapshotCapture kind=multipart summary JSON shape
  - phase: 24-matching-studio-try-match-multipart
    provides: TryMatchService 3-arg vs 6-arg BodySnapshot split
provides:
  - SnapshotBodyReconstructor inverse of multipart summary → MultipartPartView
  - Result.multipartOpaque honesty flag for diagnose consumers
  - Green SnapshotBodyReconstructorTest reconstruct matrix
affects:
  - 25-03 RequestLogNearMissService diagnose-from-log body rebuild
  - 25-04 CallLogs honesty Alert for multipart-opaque

tech-stack:
  added: []
  patterns:
    - Detect kind=multipart before string BodySnapshot path
    - Result record (body, multipartOpaque) for plan-03 warnings[]

key-files:
  created:
    - src/main/java/com/mockboard/admin/SnapshotBodyReconstructor.java
    - src/test/java/com/mockboard/admin/SnapshotBodyReconstructorTest.java
  modified: []

key-decisions:
  - "rawBytes null on string reconstruct — stored text only; decodedText drives match"
  - "file:true always drops text even if summary embeds planted text"
  - "Corrupt JSON starting with { and containing \"kind\" → body=null + opaque (A5)"
  - "multipartOpaque when overflow OR any file OR valueTruncated OR overflowReason present"

patterns-established:
  - "SnapshotBodyReconstructor.Result carries multipartOpaque for Chinese warnings without re-detect"
  - "Never feed multipart summary JSON into string CONTAINS / JSON_ASSERT path"

requirements-completed: [LOGN-02]

duration: 18min
completed: 2026-08-12
---

# Phase 25 Plan 02: SnapshotBodyReconstructor multipart → BodySnapshot Summary

**Pure SnapshotBodyReconstructor maps kind=multipart summary JSON to MultipartPartView BodySnapshot with multipartOpaque honesty — never string CONTAINS on summary**

## Performance

- **Duration:** ~18 min
- **Started:** 2026-08-11T23:46:00Z
- **Completed:** 2026-08-12T00:05:00Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments

- Added `SnapshotBodyReconstructor` under `com.mockboard.admin` — inverse of `RequestSnapshotCapture.buildMultipartSummary`
- Multipart path builds 6-arg `BodySnapshot` (`decodedText=null`); string path builds 3-arg with Content-Type from headers
- Honesty `multipartOpaque` for overflow / file parts / valueTruncated / overflowReason / corrupt multipart-looking JSON
- Unit matrix green: string, text parts, file opaque, overflow, blank, corrupt, planted-text-on-file dropped

## Task Commits

1. **Task 1: Implement SnapshotBodyReconstructor** - `a1e86ab` (feat)
2. **Task 2: Unit tests for reconstruct matrix** - `f5f5369` (test)

**Plan metadata:** (this commit)

## Files Created/Modified

- `SnapshotBodyReconstructor.java` — reconstruct(bodyText, headers) → Result(body, multipartOpaque)
- `SnapshotBodyReconstructorTest.java` — AssertJ cases for D-08 matrix + A5 parse failure

## Decisions Made

- Followed plan: Result record so plan 03 can build Chinese `warnings[]` without re-detecting file/overflow
- Did not implement diagnose API (03) or CallLogs UI (04)
- pom.xml untouched (D-13)

## Deviations from Plan

None - plan executed exactly as written

## Issues Encountered

None

## Verification Results

| Check | Result |
|-------|--------|
| `mvn -q "-Dtest=SnapshotBodyReconstructorTest" test` | GREEN |
| kind=multipart before string path | verified in code + tests |
| File parts never copy text into textValue | test `filePartNeverCopiesPlantedTextIntoTextValue` |
| pom.xml | untouched |

## Next Phase Readiness

- Plan 03 can inject `SnapshotBodyReconstructor` into `RequestLogNearMissService` for diagnose-from-log
- Plan 01 (NearMissSection extract) also complete — Wave 3 (CallLogs) unblocked after 03

## Self-Check: PASSED

- SnapshotBodyReconstructor.java exists with kind=multipart detection before string path
- File parts never copy text into textValue
- Result exposes multipartOpaque
- SnapshotBodyReconstructorTest green covering string, multipart text, file opaque, overflow, blank, corrupt
- No assertion that summary JSON equals decodedText for matching
- RequestLog / Flyway / BranchSelector / pom untouched

---
*Phase: 25-call-log-near-miss*
*Completed: 2026-08-12*

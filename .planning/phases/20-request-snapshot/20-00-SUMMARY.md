---
phase: 20-request-snapshot
plan: 00
subsystem: testing
tags: [nyquist, wave0, junit, vitest, request-snapshot, CallLogEvent]

requires:
  - phase: 18-try-match-dry-run
    provides: TryMatchPanel log-seed tests + Phase 18 incomplete Alert baseline
  - phase: 07-call-logs-attribution
    provides: RequestLogIT / CallLogEvent / RequestLogWriterTest fixture spine
provides:
  - RequestSnapshotCaptureTest @Disabled unit scaffold (redact / UTF-8 truncate / null body)
  - RequestLogIT$SnapshotCapture nested IT stubs (off / oversize / Auth / list-detail)
  - TryMatchPanel + CallLogsPage describe.skip seed/expand matrix
  - CallLogEvent ctor site inventory for Wave 2 record shape
affects:
  - 20-02 RequestSnapshotCapture TDD
  - 20-03 finalizeLog + writer wiring
  - 20-04 GET /api/logs/{id}
  - 20-05 TryMatchPanel seed
  - 20-06 CallLogsPage expand

tech-stack:
  added: []
  patterns:
    - "Wave 0 @Disabled / describe.skip stubs with named cases before production capture"
    - "No class-level snapshot-enabled=true on IT scaffold (T-20-00 / D-01)"

key-files:
  created:
    - src/test/java/com/mockboard/dispatch/RequestSnapshotCaptureTest.java
  modified:
    - src/test/java/com/mockboard/admin/RequestLogIT.java
    - src/test/java/com/mockboard/logging/RequestLogWriterTest.java
    - mock-board-ui/src/components/TryMatchPanel.test.tsx
    - mock-board-ui/src/components/CallLogsPage.test.tsx

key-decisions:
  - "Wave 0 assertions document D-09/D-02/null-body contracts without RequestSnapshotCapture production class (compile-safe @Disabled)"
  - "SnapshotCapture nested IT has no class-level snapshot-enabled=true (T-20-00)"
  - "SNAP-01..04 remain open — stubs only; mark-complete deferred to feature waves"

patterns-established:
  - "Nyquist Wave 0: @Disabled JUnit + describe.skip Vitest naming later verify targets"
  - "CallLogEvent fixture inventory comment on sampleEvent lists all Wave 2 ctor sites"

requirements-completed: []  # Wave 0 scaffolds only; SNAP-* land in 20-01..20-06

coverage:
  - id: D1
    description: RequestSnapshotCaptureTest scaffold with redact / UTF-8 truncate / null-body named cases
    requirement: SNAP-02
    verification:
      - kind: unit
        ref: mvn -q -Dtest=RequestSnapshotCaptureTest test (3 skipped @Disabled)
        status: pass
    human_judgment: false
  - id: D2
    description: RequestLogIT nested SnapshotCapture stubs for off / oversize / Auth / list-detail
    requirement: SNAP-04
    verification:
      - kind: integration
        ref: mvn -q -Dtest=RequestSnapshotCaptureTest "-Dit.test=com.mockboard.admin.RequestLogIT$SnapshotCapture" verify (4 skipped)
        status: pass
    human_judgment: false
  - id: D3
    description: TryMatchPanel + CallLogsPage Vitest skip matrix for seedCompleteness / expand snapshot
    requirement: SNAP-03
    verification:
      - kind: automated_ui
        ref: npx vitest run TryMatchPanel.test.tsx CallLogsPage.test.tsx --maxWorkers=1 --pool=threads (6 skipped)
        status: pass
    human_judgment: false
  - id: D4
    description: CallLogEvent construction sites inventoried for Wave 2 snapshot field
    requirement: SNAP-01
    verification:
      - kind: other
        ref: RequestLogWriterTest.sampleEvent javadoc inventory
        status: pass
    human_judgment: false

duration: 23min
completed: 2026-08-04
status: complete
---

# Phase 20 Plan 00: Wave 0 test stubs + CallLogEvent fixture inventory Summary

**Nyquist Wave 0 scaffolds for request-snapshot capture/IT/Vitest plus CallLogEvent ctor inventory — suites stay green under @Disabled / describe.skip.**

## Performance

- **Duration:** 23 min
- **Started:** 2026-08-04T11:27:23Z
- **Completed:** 2026-08-04T11:50:00Z
- **Tasks:** 2/2
- **Files modified:** 5

## Accomplishments

- Added `@Disabled` `RequestSnapshotCaptureTest` covering Auth/Cookie redaction, UTF-8 byte truncate, and null-body contracts (D-16)
- Nested `RequestLogIT$SnapshotCapture` with `@Disabled` methods for default-off, oversize truncate, Auth plaintext, list-vs-detail (no class-level snapshot-on — T-20-00)
- Vitest `describe.skip` matrices for Try Match seed completeness + Call Logs expand/已截断
- Documented every `CallLogEvent` construction site Wave 2 must update (D-06)

## Task Commits

Each task was committed atomically:

1. **Task 1: Scaffold RequestSnapshotCaptureTest + admin IT nested stubs** - `944120c` (test)
2. **Task 2: Vitest matrix stubs + CallLogEvent fixture inventory** - `b3f16ea` (test)

**Plan metadata:** `a86389b` (docs: complete Wave 0 request-snapshot stub plan)

## Files Created/Modified

- `src/test/java/com/mockboard/dispatch/RequestSnapshotCaptureTest.java` — @Disabled unit scaffold (D-02/D-09/D-16)
- `src/test/java/com/mockboard/admin/RequestLogIT.java` — nested `SnapshotCapture` IT stubs
- `src/test/java/com/mockboard/logging/RequestLogWriterTest.java` — CallLogEvent ctor inventory on `sampleEvent`
- `mock-board-ui/src/components/TryMatchPanel.test.tsx` — skip matrix BODY_FULL / BODY_PARTIAL / QUERY_HEADERS / METHOD_PATH_ONLY + getLog
- `mock-board-ui/src/components/CallLogsPage.test.tsx` — skip expand getLog/已截断 + absent-snapshot omit

## Decisions Made

- Keep Wave 0 compile-safe without production `RequestSnapshotCapture` — assertions document contracts; 20-02 removes `@Disabled` and wires real calls
- Nested IT stubs omit class-level `mock.logs.snapshot-enabled=true` (threat T-20-00 / D-01)
- Do not mark SNAP-01..04 complete from this plan — scaffolding only

## Deviations from Plan

None - plan executed exactly as written.

### Verify command note

Plan verify used `mvn verify -Dit.test=…` which also runs the full surefire suite. Host has pre-existing unrelated surefire failures (`MockEndpointApiTest.listReturnsFlywaySeed`, `MockEndpointRepositoryH2Test.flywaySeedIsReadable`). Scoped verify with `-Dtest=RequestSnapshotCaptureTest` + `-Dit.test=…$SnapshotCapture` under JDK 21 confirmed Wave 0 stubs green (3 + 4 skipped). Documented for later waves; not a Rule 1/3 fix (out of scope).

## Threat Flags

None — Wave 0 test scaffolding only; no new persist/API surface.

## Known Stubs

| Stub | File | Reason |
|------|------|--------|
| `@Disabled` RequestSnapshotCaptureTest | RequestSnapshotCaptureTest.java | Enable in 20-02 when helper lands |
| `@Disabled` SnapshotCapture IT methods | RequestLogIT.java | Enable in 20-03/20-04 |
| `describe.skip` Phase 20 snapshot seed | TryMatchPanel.test.tsx | Enable in 20-05 |
| `describe.skip` Phase 20 request snapshot expand | CallLogsPage.test.tsx | Enable in 20-06 |

Intentional Wave 0 stubs — do not block plan goal (scaffold + inventory).

## Self-Check: PASSED

- FOUND: `src/test/java/com/mockboard/dispatch/RequestSnapshotCaptureTest.java`
- FOUND: `RequestLogIT` nested `SnapshotCapture`
- FOUND: TryMatchPanel/CallLogsPage skip matrices
- FOUND: CallLogEvent inventory comment on `sampleEvent`
- FOUND commits: `944120c`, `b3f16ea`

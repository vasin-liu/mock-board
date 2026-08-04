---
phase: 20-request-snapshot
plan: 03
subsystem: logging
tags: [request-snapshot, finalizeLog, CallLogEvent, redact, truncate, SNAP-01, SNAP-02, SNAP-04]

requires:
  - phase: 20-request-snapshot
    provides: Flyway V5 + RequestLog snapshot columns + SeedCompleteness (20-01)
  - phase: 20-request-snapshot
    provides: RequestSnapshotCapture + RequestSnapshotPayload (20-02)
provides:
  - mock.logs.snapshot-enabled / snapshot-body-max-bytes / snapshot-redact-headers yml+env (default off)
  - CallLogEvent.nullable RequestSnapshotPayload + RequestLogWriter column mapping
  - MockDispatchFilter.finalizeLog capture wiring (MatchRequest → enqueue)
  - Green admin RequestLogIT$SnapshotCapture DefaultOff/WhenEnabled ITs
affects:
  - 20-04 list flags + GET /api/logs/{id} detail + seedCompleteness
  - 20-05/20-06 Try Match seed + Call Logs UI

tech-stack:
  added: []
  patterns:
    - "yml/env opt-in snapshot knobs mirror Phase 7 retention/queue (D-01..D-03)"
    - "Capture only in finalizeLog from MatchRequest; never re-read servlet stream (D-06)"
    - "Nested @SpringBootTest DefaultOff vs WhenEnabled for property isolation in SnapshotCapture ITs"

key-files:
  created: []
  modified:
    - src/main/resources/application.yml
    - src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java
    - src/main/java/com/mockboard/dispatch/MockDispatchFilter.java
    - src/main/java/com/mockboard/logging/CallLogEvent.java
    - src/main/java/com/mockboard/logging/RequestLogWriter.java
    - src/test/java/com/mockboard/logging/RequestLogWriterTest.java
    - src/test/java/com/mockboard/logging/RequestLogIT.java
    - src/test/java/com/mockboard/admin/RequestLogIT.java

key-decisions:
  - "Optional snapshot-redact-headers CSV unioned with fixed four-name denylist at filter bean construction"
  - "Writer maps empty query/headers maps to null columns when payload present but empty; null event.snapshot leaves present/truncated false"
  - "SnapshotCapture ITs assert via RequestLogRepository entity after async flush (detail API deferred to 20-04)"

patterns-established:
  - "requestBodyTruncated = match buffer; requestSnapshotTruncated = persist cap (D-07) proven in oversize IT"
  - "Failsafe nested filter: RequestLogIT$SnapshotCapture* to include DefaultOff/WhenEnabled contexts"

requirements-completed: [SNAP-01, SNAP-02, SNAP-04]

coverage:
  - id: D1
    description: Default-off leaves snapshot columns null/absent after mock-plane call (SNAP-04)
    requirement: SNAP-04
    verification:
      - kind: integration
        ref: mvn -q test-compile "-Dit.test=com.mockboard.admin.RequestLogIT$SnapshotCapture*" failsafe:integration-test failsafe:verify — SnapshotCapture$DefaultOff#snapshotDisabled_storesNoBodyQueryOrHeaders
        status: pass
    human_judgment: false
  - id: D2
    description: Enabled oversize body → requestSnapshotTruncated + UTF-8 length ≤ cap; requestBodyTruncated independent (SNAP-01)
    requirement: SNAP-01
    verification:
      - kind: integration
        ref: RequestLogIT$SnapshotCapture$WhenEnabled#snapshotEnabled_oversizeBody_setsTruncatedAndRespectsCap
        status: pass
    human_judgment: false
  - id: D3
    description: Authorization/Cookie stored as [REDACTED] only; other headers preserved (SNAP-02)
    requirement: SNAP-02
    verification:
      - kind: integration
        ref: RequestLogIT$SnapshotCapture$WhenEnabled#snapshotEnabled_authorizationHeaderNotPersistedAsPlaintext
        status: pass
    human_judgment: false
  - id: D4
    description: Writer maps nullable RequestSnapshotPayload; null payload preserves Phase 7 empty snapshot columns
    requirement: SNAP-01
    verification:
      - kind: unit
        ref: mvn -q -Dtest=RequestLogWriterTest test
        status: pass
    human_judgment: false
  - id: D5
    description: Full admin RequestLogIT including retention still green with snapshot columns
    requirement: SNAP-01
    verification:
      - kind: integration
        ref: mvn -q "-Dit.test=com.mockboard.admin.RequestLogIT" failsafe:integration-test failsafe:verify (14 tests, 0 failures, 1 skipped Wave-3 stub)
        status: pass
    human_judgment: false

duration: 42min
completed: 2026-08-04
status: complete
---

# Phase 20 Plan 03: Wire Snapshot Capture + ITs Summary

**Opt-in request snapshot persist path: yml default-off, finalizeLog → CallLogEvent → async writer, proven by DefaultOff/redact/truncate ITs.**

## Performance

- **Duration:** 42 min
- **Started:** 2026-08-04T13:09:26Z
- **Completed:** 2026-08-04T13:51:00Z
- **Tasks:** 2/2
- **Files modified:** 8

## Accomplishments

- Shipped `mock.logs.snapshot-enabled=false` / `snapshot-body-max-bytes=65536` / optional `snapshot-redact-headers` with env overrides
- Extended `CallLogEvent` + `RequestLogWriter` for nullable `RequestSnapshotPayload`; wired filter config into `MockDispatchFilter`
- `finalizeLog` captures from `MatchRequest` when enabled; green SNAP-01/02/04 nested ITs (entity assertions after flush)

## Task Commits

1. **Task 1: Config + CallLogEvent + writer mapping** - `98d1dcf` (feat)
2. **Task 2: finalizeLog capture + SnapshotCapture ITs** - `3dc3da8` (feat)

**Plan metadata:** `e0c7010` (docs SUMMARY+roadmap+reqs), `62ff290` / `351519a` (STATE follow-ups)

## Files Created/Modified

- `src/main/resources/application.yml` — snapshot knobs + D-10 residual-risk comment
- `src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java` — `@Value` + CSV split into filter bean
- `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` — snapshot fields + finalizeLog capture
- `src/main/java/com/mockboard/logging/CallLogEvent.java` — nullable `RequestSnapshotPayload snapshot`
- `src/main/java/com/mockboard/logging/RequestLogWriter.java` — toEntity snapshot column mapping
- `src/test/java/com/mockboard/logging/RequestLogWriterTest.java` — null + present payload mapping tests
- `src/test/java/com/mockboard/logging/RequestLogIT.java` — CallLogEvent ctor null snapshot arg
- `src/test/java/com/mockboard/admin/RequestLogIT.java` — SnapshotCapture DefaultOff/WhenEnabled ITs

## Decisions Made

- Extra redact headers via comma-separated yml (Claude discretion from RESEARCH) unioned with fixed Auth/Cookie denylist
- Repository/entity assertions for present/truncated/body/redaction (GET detail deferred to 20-04)
- Nested `DefaultOff` / `WhenEnabled` `@SpringBootTest` contexts under `SnapshotCapture` for property isolation

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Failsafe nested-class filter needed wildcard for DefaultOff/WhenEnabled**
- **Found during:** Task 2
- **Issue:** Exact `-Dit.test=...RequestLogIT$SnapshotCapture` did not reliably execute nested `@SpringBootTest` children; stale/zero-run reports when skipping `test-compile`
- **Fix:** Structure as `SnapshotCapture$DefaultOff` / `$WhenEnabled`; run with `RequestLogIT$SnapshotCapture*` after `test-compile`; skip frontend via failsafe goals only (no `verify` package/npm)
- **Files modified:** `src/test/java/com/mockboard/admin/RequestLogIT.java`
- **Verification:** failsafe XML tests=4 under SnapshotCapture filter (1 skipped Wave-3); full RequestLogIT tests=14 failures=0
- **Committed in:** `3dc3da8`

**2. [Rule 2 - Critical] Combined TDD RED/GREEN into single feat commit for Task 2**
- **Found during:** Task 2
- **Issue:** First RED attempt ran stale classes / empty suite before capture existed; separate RED commit would not have proven failing enabled cases
- **Fix:** Implement finalizeLog + live ITs together; document TDD gate note below
- **Files modified:** filter + RequestLogIT
- **Committed in:** `3dc3da8`

---

**Total deviations:** 2 auto-fixed (Rule 3, Rule 2)
**Impact on plan:** Correctness/verification only; no scope creep. SNAP-03 / detail API still Wave 3.

## TDD Gate Compliance

- Plan Task 2 has `tdd="true"`; separate `test(...)` RED commit was **not** produced (see deviation 2).
- GREEN behavior is covered by `3dc3da8` feat commit + green failsafe reports.

## Issues Encountered

- PowerShell `$` escaping for failsafe `it.test` nested class names — use backtick-`$` and prefer `test-compile` before failsafe goals
- Full `mvn verify` still risks frontend `prepare-package` npm — used failsafe goals only per wave note

## User Setup Required

None - no external service configuration required. Operators opt in via `MOCK_LOG_SNAPSHOT_ENABLED=true` (and optional body/redact env vars) when desired.

## Next Phase Readiness

- Persist path ready for 20-04 list metadata flags + `GET /api/logs/{id}` + `seedCompleteness`
- Wave 3 stub `listOmitsBodyFields_detailByIdReturnsSnapshot` remains `@Disabled` until 20-04
- Retention FIFO unchanged (D-17) — full RequestLogIT green

## Self-Check: PASSED

- FOUND: `src/main/resources/application.yml` (`snapshot-enabled`)
- FOUND: `CallLogEvent` / `RequestLogWriter` / `MockDispatchFilter` capture wiring
- FOUND: commits `98d1dcf`, `3dc3da8`
- FOUND: failsafe SnapshotCapture + full RequestLogIT green

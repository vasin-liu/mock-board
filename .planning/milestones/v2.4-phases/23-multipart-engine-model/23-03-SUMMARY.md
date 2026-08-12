---
phase: 23-multipart-engine-model
plan: 03
subsystem: engine
tags: [multipart, BodySnapshot, RequestBodyReader, Parts, soft-miss, caps, MPART-02, MPART-04]

requires:
  - phase: 23-multipart-engine-model/02
    provides: "Tomcat casual multipart + multipart-max-* yml keys"
provides:
  - "Parts-aware BodySnapshot with MultipartPartView + overflow flags (D-01..D-06)"
  - "Capped RequestBodyReader.getParts path (never null for multipart/*)"
  - "MockDispatchFilterConfig injects multipart-max-parts / multipart-max-part-bytes"
affects:
  - 23-04 BodyMatcher MULTIPART_FIELDS match/diagnose
  - 23-06 RequestSnapshotCapture multipart-safe summary
  - 23-08 MultipartDispatchIT live mock.port proof

tech-stack:
  added: []
  patterns:
    - "BodySnapshot compact 3-arg ctor for non-multipart call sites; full 6-arg for Parts"
    - "Multipart path: getParts only; soft-miss overflow reasons PART_COUNT|PART_BYTES|TOTAL_BYTES|PARSE_FAILURE"
    - "File parts: metadata only (name + submittedFilename); text parts UTF-8 ≤ multipart-max-part-bytes"

key-files:
  created: []
  modified:
    - src/main/java/com/mockboard/dispatch/RequestBodyReader.java
    - src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java
    - src/test/java/com/mockboard/dispatch/RequestBodyReaderTest.java

key-decisions:
  - "BodySnapshot gained compact ctor so legacy new BodySnapshot(raw,text,ct) call sites keep compiling without mechanical rewrites"
  - "Overflow reason uses stable English keys (PART_COUNT/PART_BYTES/TOTAL_BYTES/PARSE_FAILURE); Chinese copy frozen in plan 04 BodyMatcher"
  - "decodedText stays null on multipart path (D-11) — never expose raw boundary bytes"

patterns-established:
  - "RequestBodyReader(maxBytes, maxParts, maxPartBytes) with 1-arg defaulting to 32/65536"
  - "Over-cap / getParts failure → non-null BodySnapshot(multipartOverflow=true) never 500"

requirements-completed: [MPART-02, MPART-04]

duration: 68min
completed: 2026-08-09
---

# Phase 23 Plan 03: Parts-aware BodySnapshot + capped RequestBodyReader Summary

**Multipart Content-Type now yields a capped Parts-aware `BodySnapshot` (never null) with soft-miss overflow flags, wired from `multipart-max-*` yml (D-01..D-06 / MPART-02/04).**

## Performance

- **Duration:** 68 min
- **Started:** 2026-08-09T07:01:59Z
- **Completed:** 2026-08-09T08:10:00Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments

- Killed multipart→null landmine: `Content-Type multipart/*` always returns non-null `BodySnapshot` via `request.getParts()` only (D-01/D-02)
- Enforced max parts / per-part / total byte caps; over-cap and parse failures set `multipartOverflow` + stable reason key (D-04/D-05)
- File parts store name + submittedFilename only; text parts UTF-8 buffered ≤ `multipart-max-part-bytes` (D-06)
- Injected caps from `mock.matching.multipart-max-parts` / `multipart-max-part-bytes` in `MockDispatchFilterConfig`

## Task Commits

Each task was committed atomically:

1. **Task 1: RED — invert multipart null test + over-cap cases** - `238691b` (test)
2. **Task 2: GREEN — enrich BodySnapshot + capped getParts + wire caps** - `fd6a8fb` (feat)

**Plan metadata:** `15e1dac` (docs: complete plan)

## Files Created/Modified

- `src/main/java/com/mockboard/dispatch/RequestBodyReader.java` - MultipartPartView + overflow flags; capped Parts parse
- `src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java` - `@Value` wiring for multipart cap keys
- `src/test/java/com/mockboard/dispatch/RequestBodyReaderTest.java` - inverted landmine + over-cap unit coverage

## Decisions Made

- Kept a compact `BodySnapshot(raw, decoded, contentType)` constructor so TryMatchService / matcher tests need no churn; multipart fields default empty/false
- Overflow reasons are machine keys (`PART_COUNT`, `PART_BYTES`, `TOTAL_BYTES`, `PARSE_FAILURE`) — Chinese diagnose strings deferred to plan 04 per RESEARCH freeze-in-test
- Non-multipart oversize still returns `null` (pre-existing soft-miss); only multipart path is non-null-by-contract

## Deviations from Plan

### Auto-fixed Issues

None - plan executed as written with one intentional compatibility choice:

**1. [Rule 2 - Critical] Compact BodySnapshot ctor instead of grepping every call site**
- **Found during:** Task 2
- **Issue:** Plan listed mechanical updates to TryMatchService + several tests for new record components
- **Fix:** Added compact 3-arg constructor delegating to full 6-arg with empty parts / overflow=false — same compile-safety, zero behavior change for non-multipart
- **Files modified:** `RequestBodyReader.java` only
- **Verification:** `RequestBodyReaderTest` green; `RequestSnapshotCaptureTest` green
- **Committed in:** `fd6a8fb`

## Threat Mitigations Applied

| Threat ID | Mitigation |
|-----------|------------|
| T-23-05 | maxParts=32, maxPartBytes=64KiB, total≤request-body-max-bytes; no readAllBytes on file parts |
| T-23-06 | Catch IllegalStateException/ServletException/IOException from getParts → overflow soft-miss |
| T-23-07 | Overflow reason keys only — no stack traces in snapshot |
| T-23-SC | Zero new Maven deps |

## Known Stubs

None — Parts view is real; BodyMatcher MULTIPART_FIELDS logic intentionally deferred to plan 04.

## TDD Gate Compliance

1. RED: `238691b` test(23-03) — failing Parts-aware assertions
2. GREEN: `fd6a8fb` feat(23-03) — implementation; `RequestBodyReaderTest` green

## Verification Results

- `mvn -q "-Dtest=RequestBodyReaderTest" test` — PASS
- `mvn -q "-Dtest=RequestSnapshotCaptureTest" test` — PASS (BodySnapshot compact ctor compatibility)

## Self-Check: PASSED

- FOUND: `src/main/java/com/mockboard/dispatch/RequestBodyReader.java` (MultipartPartView)
- FOUND: `src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java` (multipart-max-parts)
- FOUND: `src/test/java/com/mockboard/dispatch/RequestBodyReaderTest.java` (multipart)
- FOUND: commit `238691b`
- FOUND: commit `fd6a8fb`

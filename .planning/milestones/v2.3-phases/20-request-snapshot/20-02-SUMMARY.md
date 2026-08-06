---
phase: 20-request-snapshot
plan: 02
subsystem: logging
tags: [request-snapshot, redact, utf8-truncate, tdd, CallLogEvent]

requires:
  - phase: 20-request-snapshot
    provides: Wave 0 RequestSnapshotCaptureTest @Disabled scaffold (20-00)
provides:
  - RequestSnapshotCapture redact + UTF-8 byte truncate helper
  - RequestSnapshotPayload nested immutable record for CallLogEvent
  - Green RequestSnapshotCaptureTest (D-02, D-09, D-10, D-16)
affects:
  - 20-03 finalizeLog + writer wiring
  - 20-04 GET /api/logs/{id} detail payload

tech-stack:
  added: []
  patterns:
    - "Write-time header denylist → [REDACTED] before queue/DB (D-09)"
    - "UTF-8 byte-safe truncate ending on valid code-point boundary (D-02)"
    - "MatchRequest buffers only — never servlet InputStream (D-06)"

key-files:
  created:
    - src/main/java/com/mockboard/dispatch/RequestSnapshotCapture.java
    - src/main/java/com/mockboard/logging/RequestSnapshotPayload.java
  modified:
    - src/test/java/com/mockboard/dispatch/RequestSnapshotCaptureTest.java

key-decisions:
  - "Optional extra redact names accepted as List (yml comma-split deferred to 20-03)"
  - "RequestSnapshotPayload uses Map.copyOf + List.copyOf null-safe empties like AttributionPayload"
  - "present=true whenever capture() is called; disabled path stays outside helper"

patterns-established:
  - "TDD RED stubs return wrong payload so Surefire reports assertion failures before GREEN"
  - "Fixed four-name denylist always unioned with optional extras via Locale.ROOT lower"

requirements-completed: []  # SNAP-01/02 write-path helper only; mark-complete deferred until 20-03+ wiring/ITs land full reqs

coverage:
  - id: D1
    description: Sensitive headers Authorization / Proxy-Authorization / Cookie / Set-Cookie redacted to [REDACTED]; other headers unchanged
    requirement: SNAP-02
    verification:
      - kind: unit
        ref: mvn -q -Dtest=RequestSnapshotCaptureTest#redactsAuthorizationAndCookieHeaderValues test
        status: pass
    human_judgment: false
  - id: D2
    description: Optional extra redact header names from config list also redacted
    requirement: SNAP-02
    verification:
      - kind: unit
        ref: mvn -q -Dtest=RequestSnapshotCaptureTest#redactsOptionalExtraHeaderNamesFromConfig test
        status: pass
    human_judgment: false
  - id: D3
    description: Oversized body truncated by UTF-8 bytes ≤ max with truncated=true on valid boundary
    requirement: SNAP-01
    verification:
      - kind: unit
        ref: mvn -q -Dtest=RequestSnapshotCaptureTest#truncatesBodyByUtf8BytesAndSetsTruncatedTrue,RequestSnapshotCaptureTest#truncatesMultibyteUtf8OnValidBoundary test
        status: pass
    human_judgment: false
  - id: D4
    description: Under-cap body and null BodySnapshot paths (full text / absent body, truncated=false, present=true)
    requirement: SNAP-01
    verification:
      - kind: unit
        ref: mvn -q -Dtest=RequestSnapshotCaptureTest#underCapBodyReturnsFullTextWithTruncatedFalse,RequestSnapshotCaptureTest#nullBodySnapshotLeavesBodyTextAbsent test
        status: pass
    human_judgment: false

duration: 24min
completed: 2026-08-04
status: complete
---

# Phase 20 Plan 02: RequestSnapshotCapture redact + UTF-8 truncate Summary

**First-party RequestSnapshotCapture with Auth/Cookie denylist → `[REDACTED]` and UTF-8 byte-safe body truncate, gated by green unit tests.**

## Performance

- **Duration:** 24 min
- **Started:** 2026-08-04T12:02:00Z
- **Completed:** 2026-08-04T12:26:00Z
- **Tasks:** 2/2
- **Files modified:** 3

## Accomplishments

- Enabled Wave 0 `@Disabled` unit scaffold into live assertions (Auth/Cookie redact, optional extras, oversize/multibyte truncate, under-cap, null body)
- Implemented `RequestSnapshotPayload` with defensive map/list copies
- Implemented `RequestSnapshotCapture.capture` — fixed four-name denylist ∪ extras, UTF-8 boundary truncate, no servlet stream / no body field redaction

## Task Commits

Each task was committed atomically:

1. **Task 1: RED — enable RequestSnapshotCaptureTest assertions** - `5f35af4` + `7e14543` (test)
2. **Task 2: GREEN — RequestSnapshotPayload + RequestSnapshotCapture** - `c44dfdf` (feat)

**Plan metadata:** `342f4bd` / `813641a` (docs: complete RequestSnapshotCapture redact+truncate plan)

## Files Created/Modified

- `src/main/java/com/mockboard/dispatch/RequestSnapshotCapture.java` — redact denylist + UTF-8 truncate helper
- `src/main/java/com/mockboard/logging/RequestSnapshotPayload.java` — nested immutable snapshot payload
- `src/test/java/com/mockboard/dispatch/RequestSnapshotCaptureTest.java` — enabled unit gate (6 tests)

## Decisions Made

- Helper always returns `present=true`; `snapshot-enabled=false` short-circuit stays in finalizeLog (20-03)
- Extra redact names take `List<String>` now; comma-separated yml property wired in 20-03
- No body JSON-key denylist (D-10)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] RED stubs so Surefire reports assertion failures**
- **Found during:** Task 1 (RED gate)
- **Issue:** Acceptance requires tests compile/run with failing assertions; production classes did not exist yet
- **Fix:** Landed intentionally wrong stub `capture`/`RequestSnapshotPayload` in RED so Surefire reported 6 failures (not skip/Disabled/compile-only)
- **Files modified:** `RequestSnapshotCapture.java`, `RequestSnapshotPayload.java`
- **Verification:** `mvn -Dtest=RequestSnapshotCaptureTest` → 6 failures, 0 skipped
- **Committed in:** `5f35af4` (Task 1)

**2. [Rule 3 - Blocking] Split RED test enablement into follow-up commit**
- **Found during:** Task 1 commit
- **Issue:** First RED commit staged stubs but missed the test file (working-tree race)
- **Fix:** Immediate second `test(20-02)` commit with enabled assertions
- **Files modified:** `RequestSnapshotCaptureTest.java`
- **Verification:** Diff vs HEAD shows `@Disabled` removed + real capture calls
- **Committed in:** `7e14543` (Task 1)

**3. [Rule 2 - Critical] Revert premature SNAP-01/02 mark-complete**
- **Found during:** State/docs wrap-up (parallel with 20-01)
- **Issue:** Plan frontmatter lists SNAP-01/02 but this plan only delivers the capture helper — persist/IT wiring is 20-03+
- **Fix:** `aec74ac` cleared REQUIREMENTS checkboxes; SUMMARY `requirements-completed` left empty
- **Files modified:** `.planning/REQUIREMENTS.md`, `20-02-SUMMARY.md`
- **Committed in:** `aec74ac` (+ follow-up SUMMARY sync)

---

**Total deviations:** 3 auto-fixed (2 blocking + 1 critical correctness)
**Impact on plan:** Necessary for TDD RED gate; no scope creep; Flyway V5 / RequestLog entity left to 20-01; SNAP-* remain Pending until wiring waves.

## Issues Encountered

- Host default `java` on PATH is 8; Maven toolchains / `JAVA_HOME=E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9` required for surefire

## TDD Gate Compliance

- RED: `5f35af4` + `7e14543` (`test(20-02):…`) — 6 failing assertions
- GREEN: `c44dfdf` (`feat(20-02):…`) — suite exit 0
- REFACTOR: not needed

## Known Stubs

None — Wave 0 `@Disabled` removed; helper fully implements capture/redact/truncate for unit scope. Filter wiring remains 20-03 (intentional out of this plan).

## Threat Flags

None beyond plan threat model — redaction/truncate mitigate T-20-04 / T-20-05 at helper boundary; no new network endpoints.

## Self-Check: PASSED

- FOUND: `src/main/java/com/mockboard/dispatch/RequestSnapshotCapture.java`
- FOUND: `src/main/java/com/mockboard/logging/RequestSnapshotPayload.java`
- FOUND: `src/test/java/com/mockboard/dispatch/RequestSnapshotCaptureTest.java`
- FOUND commits: `5f35af4`, `7e14543`, `c44dfdf`

---
*Phase: 20-request-snapshot*
*Completed: 2026-08-04*

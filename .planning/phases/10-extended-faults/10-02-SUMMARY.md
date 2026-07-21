---
phase: 10-extended-faults
plan: 02
subsystem: api
tags: [malformed-response, tomcat, so-linger, fault-injection, junit]

requires:
  - phase: 10-01
    provides: MockConfig.MalformedPreset / FaultMode enums on ResponseBranch
provides:
  - MalformedResponseFactory with deterministic UTF-8 byte rules (truncated / +17 CL / invalid_json)
  - TomcatConnectionFaults closeEstablishedConnection vs resetConnection (SO_LINGER 0)
affects: [10-03 ExtendedFaultExecutor, FaultDispatchIT]

tech-stack:
  added: []
  patterns:
    - "Pure MalformedPayload factory — raw body only, never template/script"
    - "Separate closeGracefully vs reset(socket) paths for D-08"

key-files:
  created:
    - src/main/java/com/mockboard/dispatch/MalformedResponseFactory.java
    - src/main/java/com/mockboard/dispatch/TomcatConnectionFaults.java
    - src/test/java/com/mockboard/dispatch/MalformedResponseFactoryTest.java
    - src/test/java/com/mockboard/dispatch/TomcatConnectionFaultsTest.java
  modified: []

key-decisions:
  - "MalformedPayload record carries bodyBytes, contentLength, status, contentType, closeAfterWrite"
  - "Tomcat unwrap: RequestFacade → Catalina Request → coyote hook (AbstractProcessor) → SocketWrapperBase → NioChannel → Socket"
  - "Package-visible closeGracefully/reset for Mockito unit proof of linger separation"

patterns-established:
  - "FAULT-06 byte rules locked in unit fixtures before dispatch IT"
  - "D-08: never share one close path for timeout/close vs connection_reset"

requirements-completed: [FAULT-05, FAULT-06]

duration: 22min
completed: 2026-07-21
---

# Phase 10 Plan 02: MalformedResponseFactory + TomcatConnectionFaults Summary

**Deterministic malformed UTF-8 presets (truncate / CL+17 / bang-corrupt) plus distinct Tomcat FIN vs SO_LINGER(0) RST helpers, unit-locked for ExtendedFaultExecutor**

## Performance

- **Duration:** 22 min
- **Started:** 2026-07-21T06:56:58Z
- **Completed:** 2026-07-21T07:19:00Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments

- Locked FAULT-06 byte rules in `MalformedResponseFactory` / `MalformedPayload` (status 200, application/json, no renderers)
- Implemented `TomcatConnectionFaults` with separate graceful close and linger-0 RST entry points (D-08)
- Unit tests cover +17 CL offset, empty truncated path, first-char `!`, and Mockito linger separation

## Task Commits

Each task was committed atomically:

1. **Task 1: RED unit tests for MalformedResponseFactory byte rules** - `8a3d662` (test)
2. **Task 2: Implement MalformedResponseFactory and TomcatConnectionFaults** - `a573225` (feat)

**Plan metadata:** (this commit)

## Files Created/Modified

- `src/main/java/com/mockboard/dispatch/MalformedResponseFactory.java` — preset → MalformedPayload transformers
- `src/main/java/com/mockboard/dispatch/TomcatConnectionFaults.java` — Catalina unwrap + close vs RST
- `src/test/java/com/mockboard/dispatch/MalformedResponseFactoryTest.java` — Pattern 3 fixtures
- `src/test/java/com/mockboard/dispatch/TomcatConnectionFaultsTest.java` — API + linger path smoke

## Decisions Made

- Result type named `MalformedPayload` with defensive `bodyBytes` cloning
- Coyote `ActionHook` field used to reach `AbstractProcessor.getSocketWrapper()` (MethodHandles cached)
- Observable EOF vs Connection-reset remains 10-03 IT gate; this plan proves method separation in unit tests

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 2 - Missing Critical] Keep FAULT-05/06 Pending in REQUIREMENTS until dispatch**
- **Found during:** Close-out (requirements.mark-complete)
- **Issue:** Plan frontmatter lists FAULT-05/06, but 10-01 explicitly kept them Pending until filter/IT wiring (10-03); helpers alone are not observable faults
- **Fix:** Reverted REQUIREMENTS checkboxes/traceability to Pending (same as 10-01 docs commit)
- **Files modified:** `.planning/REQUIREMENTS.md`
- **Verification:** FAULT-05/06 show Pending; SUMMARY still records plan requirement IDs
- **Committed in:** tracking docs commit after SUMMARY

---

**Total deviations:** 1 auto-fixed (1 missing critical / tracking honesty)
**Impact on plan:** No code change; avoids false “requirements complete” before ExtendedFaultExecutor.

## Issues Encountered

None

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Helpers ready for `ExtendedFaultExecutor` (10-03) to wire filter async path
- No blockers; do not touch mock-board-ui (parallel 10-05)

## Verification

- `./build.ps1 -q -Dtest=MalformedResponseFactoryTest,TomcatConnectionFaultsTest test` → EXIT=0
- Surefire: MalformedResponseFactoryTest 5/0/0; TomcatConnectionFaultsTest 4/0/0
- Grep: factory has no TemplateRenderService/ScriptRenderService imports; Tomcat has setSoLinger only on reset path

## Self-Check: PASSED

---
*Phase: 10-extended-faults*
*Completed: 2026-07-21*

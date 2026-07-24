---
phase: 02-end-to-end-skeleton
plan: 01
subsystem: testing
tags: [spring-boot, integration-test, restclient, dual-port, red-baseline, jackson3]

requires:
  - phase: 01-persistence-foundation
    provides: "DualConnectorConfig mock.port connector + admin /api/endpoints + DualConnectorStartupTest dual-port harness"
provides:
  - "Three dual-port *IT specs encoding the Phase 2 core loop (RESP-04, LIVE-01, D-03, Success Criterion 3) as failing-first integration tests"
  - "RED baseline: MockDispatchIT, PlaneIsolationIT, LiveReloadIT all fail at assertions against a cleanly-starting dual-port context"
affects: [02-02, 02-03, 02-04, 02-07]

tech-stack:
  added: []
  patterns:
    - "Dual-port RestClient IT harness: @DynamicPropertySource free-port for mock.port + RestClient.create(baseUrl) per plane"
    - "exchange((req,res) -> ...) to read 4xx status/body without throwing"

key-files:
  created:
    - src/test/java/com/mockboard/dispatch/MockDispatchIT.java
    - src/test/java/com/mockboard/dispatch/PlaneIsolationIT.java
    - src/test/java/com/mockboard/dispatch/LiveReloadIT.java
  modified: []

key-decisions:
  - "RED tests interact only over HTTP (no reference to not-yet-created RoutingTable/MockDispatchFilter) so sources compile today and fail at assertions, not compilation"
  - "PlaneIsolationIT reads the body as a raw String (not Map) so today's wrongly-exposed admin JSON array fails cleanly on the status assertion instead of throwing a Jackson deserialization error"
  - "LiveReloadIT posts a raw JSON string so it does not depend on the MockConfig record shape that 02-02 extends"

patterns-established:
  - "Failing-first dual-port integration spec under src/test/java/com/mockboard/dispatch/"

requirements-completed: []  # RESP-04 / LIVE-01 are SPECIFIED here (RED) and turn GREEN in 02-03 (filter) + 02-04 (rebuild-on-save)

duration: 16min
completed: 2026-06-23
---

# Phase 2 Plan 01: Failing-first dual-port integration harness Summary

**Three dual-port `*IT` specs (dispatch hit/miss, plane isolation, live-reload create→call) encoding RESP-04 / LIVE-01 / D-03 / Success Criterion 3 as a clean RED baseline.**

## Performance

- **Duration:** ~16 min
- **Started:** 2026-06-23T09:30:00Z
- **Completed:** 2026-06-23T09:46:00Z
- **Tasks:** 2
- **Files modified:** 3 (all created)

## Accomplishments
- `MockDispatchIT` — seeded `/hello` hit asserts 200 (RESP-04 plumbing); unknown path asserts the fixed D-03 `{error,method,path}` 404 JSON.
- `PlaneIsolationIT` — `GET /api/endpoints` on `mock.port` must be the D-03 miss, never the admin list (Success Criterion 3 / T-02-01).
- `LiveReloadIT` — create on the admin port then immediately call on `mock.port` asserts the configured body + `Content-Type` round-trip (LIVE-01 + RESP-04).
- Confirmed RED by running the three ITs against a real dual-port context: all fail at assertions, context starts cleanly on both ports (not compile/startup errors).

## Task Commits

1. **Task 1: Dual-port dispatch + plane-isolation IT scaffolds (RED)** - `e272b0a` (test)
2. **Task 2: Live-reload create→call IT scaffold (RED)** - `e76a16d` (test)

## Files Created/Modified
- `src/test/java/com/mockboard/dispatch/MockDispatchIT.java` - seeded-route hit + fixed-404-JSON miss on mock.port
- `src/test/java/com/mockboard/dispatch/PlaneIsolationIT.java` - admin API not exposed on mock.port
- `src/test/java/com/mockboard/dispatch/LiveReloadIT.java` - create then immediate mock-port call

## Decisions Made
- Tests touch only the existing HTTP surface so they compile now and fail at assertions (intended RED).
- `PlaneIsolationIT` reads the body as String to avoid a Jackson array→Map error on the currently-exposed admin list, yielding a clean assertion failure.

## Deviations from Plan

**1. [Rule 1 - Bug] PlaneIsolationIT body extraction**
- **Found during:** Task 1 (running the RED confirmation)
- **Issue:** Reading the mock-port `/api/endpoints` body into `Map` threw a Jackson `MismatchedInputException` (today it serves the admin JSON *array*), surfacing as an ERROR instead of a clean assertion FAILURE.
- **Fix:** Read the raw body as `String`; the status assertion (`expected 404 but was 200`) now fails cleanly. Still validates the D-03 JSON (`contains("no mock matched")`) once the filter lands.
- **Files modified:** src/test/java/com/mockboard/dispatch/PlaneIsolationIT.java
- **Verification:** Re-ran `failsafe:integration-test -Dit.test=PlaneIsolationIT` → `Failures: 1, Errors: 0` (clean RED).
- **Committed in:** `e272b0a` (Task 1 commit)

---

**Total deviations:** 1 auto-fixed (1 bug).
**Impact on plan:** Necessary to honor the plan's "fail at assertions, not errors" RED contract. No scope creep.

## Issues Encountered
- Local environment lacked a JDK 21 Maven toolchain (`~/.m2/toolchains.xml` missing; `JAVA_HOME` pointed at JDK 8). Created `~/.m2/toolchains.xml` pointing at `zulu-jdk21.0.9` and run Maven with `JAVA_HOME` set to JDK 21. This is environment setup, not a code change.

## Next Phase Readiness
- RED baseline locked. `PlaneIsolationIT` + `MockDispatchIT` turn GREEN when 02-03 lands the dispatch filter; `LiveReloadIT` turns GREEN after 02-04 wires rebuild-on-save (validated at the Wave 4 merge).

---
*Phase: 02-end-to-end-skeleton*
*Completed: 2026-06-23*

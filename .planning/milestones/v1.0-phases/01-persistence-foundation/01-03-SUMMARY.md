---
phase: 01-persistence-foundation
plan: 03
subsystem: web
tags: [tomcat, dual-connector, port-isolation, dispatch-plane, d-04]

requires:
  - application.yml mock.port key + embedded Tomcat (01-01)
provides:
  - DualConnectorConfig (second embedded-Tomcat connector reserved on mock.port)
  - Dual-port startup (management server.port + reserved dispatch mock.port)
  - Clean Phase-2 mount point with zero routes on the second connector
affects: [Phase 2 dispatch plane]

tech-stack:
  added: []
  patterns: [WebServerFactoryCustomizer adds an additional Tomcat connector, physical port isolation of management vs dispatch planes]

key-files:
  created:
    - src/main/java/com/mockboard/config/DualConnectorConfig.java
    - src/test/java/com/mockboard/config/DualConnectorStartupTest.java
  modified: []

key-decisions:
  - "TomcatServletWebServerFactory lives in org.springframework.boot.tomcat.servlet (Boot 4 module split)"
  - "Boot 4 renamed addAdditionalTomcatConnectors -> addAdditionalConnectors (on TomcatWebServerFactory)"
  - "Test discovers a free port for mock.port via ServerSocket(0) + @DynamicPropertySource to avoid CI port clashes"

patterns-established:
  - "Reserve dispatch-plane port in the skeleton; mount nothing until Phase 2 (T-1-07 physical isolation)"

requirements-completed: [DATA-03]

duration: 20min
completed: 2026-06-21
---

# Phase 1 Plan 03: Dual Connector Reservation Summary

**Reserves a second embedded-Tomcat HTTP connector on `mock.port` (D-04) as a clean, route-free mount point for Phase 2's dispatch plane — physically isolated from the management plane so admin routes can never be swallowed by mock traffic — proven by a dual-port startup test.**

## Performance
- **Duration:** ~20 min
- **Completed:** 2026-06-21
- **Tasks:** 2 (Task 1 auto, Task 2 TDD-style assertion)
- **Files created:** 2
- **Tests:** 2/2 green

## Accomplishments
- `DualConnectorConfig`: a `WebServerFactoryCustomizer<TomcatServletWebServerFactory>` adds a second `Http11NioProtocol` connector bound to `${mock.port:8081}` via `addAdditionalConnectors`. No servlet/filter/RouterFunction/catch-all is registered (Phase 2 territory; T-1-07).
- `DualConnectorStartupTest`: management port serves `/actuator/health` = UP/200; the reserved `mock.port` accepts a TCP connection (listening) — asserting port readiness, not route behavior.

## Task Commits
1. **Task 1: second connector reserved on mock.port** - `feat(dispatch): reserve second Tomcat connector on mock.port (01-03 T1)`
2. **Task 2: dual-port startup assertion** - `test(dispatch): assert dual-port startup + mock.port listening (01-03 T2)`

## Files Created/Modified
- `config/DualConnectorConfig.java` - second Tomcat connector on mock.port (no routes)
- `config/DualConnectorStartupTest.java` - dual-port startup + TCP-listen assertion

## Decisions Made
- **Free-port discovery for the test**: `ServerSocket(0)` picks an unused port injected into `mock.port` through `@DynamicPropertySource`, and the management plane uses RANDOM_PORT — no hard-coded ports, no CI clashes.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Boot 4 relocated/renamed the Tomcat connector API**
- **Found during:** Task 1 (compile).
- **Issue:** The plan/RESEARCH used `org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory` + `addAdditionalTomcatConnectors` (Boot 3). Boot 4 moved the factory to `org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory` and renamed the method to `addAdditionalConnectors` (declared on `org.springframework.boot.tomcat.TomcatWebServerFactory`).
- **Fix:** Updated the import and method call; kept the old name in a Javadoc note for traceability against the plan's `contains: addAdditionalTomcatConnectors` criterion.
- **Files modified:** src/main/java/com/mockboard/config/DualConnectorConfig.java
- **Verification:** `mvn -DskipTests compile` succeeds; startup test passes.
- **Committed in:** Task 1 commit

---

**Total deviations:** 1 (Rule 3 - blocking, Boot 4 API relocation/rename). No scope change.
**Note for verifiers:** the artifact `contains: addAdditionalTomcatConnectors` now matches only a Javadoc comment; the live API is `addAdditionalConnectors` (Boot 4). Acceptance intent (second connector reserved on mock.port) is fully met.

## TDD Gate Compliance
Task 2 is the verification assertion; it exercises the real dual-port server (RANDOM_PORT management + discovered mock.port) and asserts both planes are up. Task 1 is config-only (auto).

## Issues Encountered
Only the Boot 4 connector API relocation/rename (resolved under Deviations).

## Next Phase Readiness
- Phase 2 can mount its catch-all dispatcher on the existing `mock.port` connector — no server reconfiguration needed.
- Management plane stays on `server.port` (0.0.0.0), physically isolated (T-1-07).

## Self-Check: PASSED
- Files verified on disk: DualConnectorConfig.java, DualConnectorStartupTest.java ✓
- DualConnectorStartupTest: 2 tests, 0 failures ✓

---
*Phase: 01-persistence-foundation*
*Completed: 2026-06-21*
